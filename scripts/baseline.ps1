<#
.SYNOPSIS
  Build and run the parity baseline (git tag baseline/wave-0) next to the current app.

.DESCRIPTION
  The baseline is the unchanged legacy Bugzooky, the oracle every later build is compared against
  (ADR-009, docs/quality-strategy.md). This script exports the tagged source with `git archive`,
  builds it with this repository's pinned Maven wrapper, and runs it on its own port so the parity
  harness (differential mode) and people can compare old and new side by side.

  Work files live in .baseline/ (git-ignored, and outside target/ so `mvnw clean` can't delete a
  running baseline's war).

.EXAMPLE
  .\scripts\baseline.ps1 build          # export + build the tagged source
  .\scripts\baseline.ps1 start          # build if needed, start in background on port 18080
  .\scripts\baseline.ps1 status
  .\scripts\baseline.ps1 stop
  .\scripts\baseline.ps1 run            # foreground (Ctrl+C to stop)
  .\scripts\baseline.ps1 start -Port 18081 -Ref baseline/wave-0
#>
param(
    [Parameter(Position = 0)]
    [ValidateSet('build', 'start', 'stop', 'status', 'run')]
    [string]$Command = 'status',
    [string]$Ref = 'baseline/wave-0',
    [int]$Port = 18080,
    [int]$StartupTimeoutSeconds = 90
)

$ErrorActionPreference = 'Stop'
$Root    = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$Work    = Join-Path $Root '.baseline'
$Src     = Join-Path $Work 'src'
$War     = Join-Path $Work 'bugzooky-baseline.war'
$PidFile = Join-Path $Work 'baseline.pid'
$RefFile = Join-Path $Work 'baseline.ref'
$Log     = Join-Path $Work 'baseline.log'
$Url     = "http://localhost:$Port/examples/"

function Invoke-Native([scriptblock]$Block) {
    # Windows PowerShell 5.1 turns a native command's stderr output (for example, Maven's JDK warnings)
    # into terminating errors under $ErrorActionPreference = 'Stop'. Run native tools with 'Continue'
    # and judge success by $LASTEXITCODE only (BUG-011).
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & $Block 2>&1 | ForEach-Object { "$_" } } finally { $ErrorActionPreference = $previous }
}

function Get-BaselineProcess {
    if (-not (Test-Path $PidFile)) { return $null }
    $procId = [int](Get-Content $PidFile -Raw).Trim()
    $proc = Get-Process -Id $procId -ErrorAction SilentlyContinue
    if ($null -eq $proc) { Remove-Item $PidFile -Force; return $null }
    return $proc
}

function Test-PortInUse([int]$p) {
    $client = New-Object System.Net.Sockets.TcpClient
    try { $client.Connect('127.0.0.1', $p); return $true } catch { return $false } finally { $client.Close() }
}

function Invoke-BaselineBuild {
    $commit = Invoke-Native { git -C $Root rev-parse --verify --quiet "$Ref^{commit}" }
    if ($LASTEXITCODE -ne 0 -or -not $commit) {
        throw "Git ref '$Ref' not found. The baseline tag is created in slice W1.S2 (see docs/devlog.md)."
    }
    $commit = $commit.Trim()
    if (Get-BaselineProcess) { throw 'Baseline is running; stop it first (.\scripts\baseline.ps1 stop).' }

    New-Item -ItemType Directory -Force $Work | Out-Null
    if (Test-Path $Src) { Remove-Item -Recurse -Force $Src }
    $zip = Join-Path $Work 'src.zip'
    Invoke-Native { git -C $Root archive --format=zip -o $zip $commit } | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'git archive failed.' }
    Expand-Archive -Path $zip -DestinationPath $Src -Force
    Remove-Item $zip -Force

    Write-Host "Building $Ref ($($commit.Substring(0, 7))) with the pinned Maven wrapper..."
    $mvnw = Join-Path $Root 'mvnw.cmd'
    $pom = Join-Path $Src 'pom.xml'
    $output = Invoke-Native { & $mvnw -q -B -f $pom package -DskipTests }
    if ($LASTEXITCODE -ne 0) {
        $output | Where-Object { $_ -notmatch '^WARNING: ' } | Select-Object -Last 30 | ForEach-Object { Write-Host $_ }
        throw "Baseline build failed (exit $LASTEXITCODE)."
    }

    Copy-Item (Join-Path $Src 'target\bugzooky-boot.war') $War -Force
    Set-Content -Path $RefFile -Value "$Ref $commit" -Encoding ascii
    Write-Host "Built baseline: $War"
}

function Start-Baseline {
    $running = Get-BaselineProcess
    if ($running) { Write-Host "Baseline already running (pid $($running.Id)) at $Url"; return }
    if (Test-PortInUse $Port) { throw "Port $Port is already in use. Use -Port to choose another." }
    if (-not (Test-Path $War)) { Invoke-BaselineBuild }

    # No -RedirectStandardOutput/-Error: redirection makes Start-Process launch Java with handle
    # inheritance, so Java would hold the caller's stdout pipe open and any caller that pipes this
    # script (CI, `| Select-String`) would hang forever (BUG-013). Spring Boot writes its own log file.
    if (Test-Path $Log) { Remove-Item $Log -Force }
    $proc = Start-Process -FilePath 'java' `
        -ArgumentList @('-jar', "`"$War`"", "--server.port=$Port", "--logging.file.name=`"$Log`"") `
        -WindowStyle Hidden -PassThru
    Set-Content -Path $PidFile -Value $proc.Id -Encoding ascii

    $deadline = (Get-Date).AddSeconds($StartupTimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if ($proc.HasExited) { throw "Baseline exited during startup (exit $($proc.ExitCode)). See $Log" }
        try {
            $r = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2 -MaximumRedirection 5
            if ($r.StatusCode -eq 200) {
                Write-Host "Baseline $(Get-Content $RefFile) running (pid $($proc.Id)) at $Url"
                return
            }
        } catch { Start-Sleep -Milliseconds 500 }
    }
    throw "Baseline did not answer on $Url within $StartupTimeoutSeconds s. See $Log"
}

function Stop-Baseline {
    $proc = Get-BaselineProcess
    if (-not $proc) { Write-Host 'Baseline is not running.'; return }
    Stop-Process -Id $proc.Id -Force
    Remove-Item $PidFile -Force
    Write-Host "Stopped baseline (pid $($proc.Id))."
}

function Show-BaselineStatus {
    $built = if (Test-Path $RefFile) { (Get-Content $RefFile -Raw).Trim() } else { 'not built' }
    $proc = Get-BaselineProcess
    $state = if ($proc) { "running (pid $($proc.Id)) at $Url" } else { 'stopped' }
    Write-Host "Baseline build: $built"
    Write-Host "Baseline app:   $state"
}

switch ($Command) {
    'build'  { Invoke-BaselineBuild }
    'start'  { Start-Baseline }
    'stop'   { Stop-Baseline }
    'status' { Show-BaselineStatus }
    'run'    {
        if (-not (Test-Path $War)) { Invoke-BaselineBuild }
        & java -jar $War "--server.port=$Port"
    }
}
