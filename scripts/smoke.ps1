<#
.SYNOPSIS
  Run the ten smoke checks against any running Bugzooky instance.

.DESCRIPTION
  Runs RemoteSmokeTest (src/test/java/.../smoke) against -BaseUrl, the app's context root, and
  prints one line per check (docs/quality-strategy.md section 5). Exits 0 only if every check passed.

  The checks log in through the REST API as the seed user scooby, or as the account the environment
  variables SMOKE_USERNAME and SMOKE_PASSWORD name (production has no seed user). S7 edits the first bug
  and restores it; S8 adds a small attachment to it. -ReadOnly skips S7 and S8 and accepts an instance
  with no bugs yet.

.EXAMPLE
  .\scripts\smoke.ps1                                          # http://localhost:8080/examples
  .\scripts\smoke.ps1 -BaseUrl https://staging.example.org/examples -ReadOnly
#>
param(
    [string]$BaseUrl = 'http://localhost:8080/examples',
    [switch]$ReadOnly
)

$ErrorActionPreference = 'Stop'
$Root   = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$Report = Join-Path $Root 'target/surefire-reports/TEST-com.legacytonew.bugzooky.smoke.RemoteSmokeTest.xml'

function Invoke-Native([scriptblock]$Block) {
    # PowerShell 5.1 turns native stderr into terminating errors under 'Stop' (BUG-011).
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & $Block 2>&1 | ForEach-Object { "$_" } } finally { $ErrorActionPreference = $previous }
}

$BaseUrl = $BaseUrl.TrimEnd('/')
$uri = [Uri]$BaseUrl
$client = New-Object System.Net.Sockets.TcpClient
try { $client.Connect($uri.Host, $uri.Port) }
catch { Write-Host "Nothing is listening at $($uri.Host):$($uri.Port) ($BaseUrl)."; exit 2 }
finally { $client.Close() }

if (Test-Path $Report) { Remove-Item $Report -Force }
$mode = if ($ReadOnly) { 'read-only' } else { 'read-write' }
Write-Host "Smoke checks against $BaseUrl ($mode)"

# Quoted -D arguments: PowerShell 5.1 splits a bare -Dname.with.dots=value in two.
$mvnw = Join-Path $Root 'mvnw.cmd'
$output = Invoke-Native { & $mvnw -q -B -f (Join-Path $Root 'pom.xml') test '-Dtest=RemoteSmokeTest' "-Dsmoke.baseUrl=$BaseUrl" "-Dsmoke.readOnly=$($ReadOnly.IsPresent.ToString().ToLower())" }
$exit = $LASTEXITCODE

if (-not (Test-Path $Report)) {
    $output | Select-Object -Last 30 | ForEach-Object { Write-Host $_ }
    Write-Host 'The smoke tests did not run (build failure?).'
    exit 1
}

[xml]$xml = Get-Content $Report -Raw -Encoding UTF8
$total = 0.0
foreach ($case in $xml.testsuite.testcase) {
    $status = if ($case.failure -or $case.error) { 'FAIL' } elseif ($case.skipped) { 'skip' } else { 'ok  ' }
    $time = [double]::Parse($case.time, [Globalization.CultureInfo]::InvariantCulture)
    $total += $time
    Write-Host ('  {0}  {1,6:0.00}s  {2}' -f $status, $time, $case.name)
    foreach ($problem in @($case.failure) + @($case.error)) {
        if ($problem) { Write-Host ('          ' + (($problem.message -split "`n" | Where-Object { $_.Trim() }) -join ' ').Substring(0, [Math]::Min(300, (($problem.message -split "`n" | Where-Object { $_.Trim() }) -join ' ').Length))) }
    }
}
$s = $xml.testsuite
Write-Host ('{0} checks, {1} failed, {2} skipped, {3:0.0}s in checks' -f $s.tests, ([int]$s.failures + [int]$s.errors), $s.skipped, $total)
exit $exit
