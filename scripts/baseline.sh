#!/usr/bin/env bash
# Build and run the parity baseline (git tag baseline/wave-0) next to the current app.
#
# The baseline is the unchanged legacy Bugzooky, the oracle every later build is compared against
# (ADR-009, docs/quality-strategy.md). This exports the tagged source with `git archive`, builds it
# with this repository's pinned Maven wrapper, and runs it on its own port.
#
# Work files live in .baseline/ (git-ignored, outside target/ so `mvnw clean` can't delete them).
#
# Usage: scripts/baseline.sh {build|start|stop|status|run}
# Env:   BASELINE_REF (default baseline/wave-0), BASELINE_PORT (default 18080),
#        BASELINE_TIMEOUT (startup seconds, default 90)
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REF="${BASELINE_REF:-baseline/wave-0}"
PORT="${BASELINE_PORT:-18080}"
TIMEOUT="${BASELINE_TIMEOUT:-90}"
WORK="$ROOT/.baseline"
SRC="$WORK/src"
WAR="$WORK/bugzooky-baseline.war"
PID_FILE="$WORK/baseline.pid"
REF_FILE="$WORK/baseline.ref"
LOG="$WORK/baseline.log"
URL="http://localhost:$PORT/examples/"

# The pid file always holds the operating system's PID, so baseline.ps1 and baseline.sh can manage
# each other's processes. Under Git Bash/MSYS on Windows, `$!` and `kill` use MSYS's own PID
# namespace, so we translate to and from Windows PIDs there (BUG-012).
is_msys() { case "$(uname -s)" in MINGW* | MSYS* | CYGWIN*) return 0 ;; esac; return 1; }

pid_alive() {
  if is_msys; then tasklist.exe //FI "PID eq $1" //NH 2>/dev/null | grep -qw "$1"
  else kill -0 "$1" 2>/dev/null; fi
}

pid_kill() {
  if is_msys; then taskkill.exe //PID "$1" //F >/dev/null
  else kill "$1"; fi
}

# The pid of whatever listens on $PORT, if its command line is this baseline's war; else nothing.
listening_baseline_pid() {
  local pid args
  if is_msys; then
    pid="$(netstat.exe -ano | tr -d '\r' | awk -v p=":$PORT" '$2 ~ p"$" && $4 == "LISTENING" {print $5; exit}')"
    [[ -n "$pid" ]] || return 1
    args="$(powershell.exe -NoProfile -Command "(Get-CimInstance Win32_Process -Filter 'ProcessId=$pid').CommandLine" | tr -d '\r')"
  else
    pid="$(lsof -t -iTCP:"$PORT" -sTCP:LISTEN 2>/dev/null | head -1)"
    [[ -n "$pid" ]] || return 1
    args="$(ps -o args= -p "$pid")"
  fi
  [[ "$args" == *bugzooky-baseline.war* ]] && echo "$pid"
}

running_pid() {
  local pid
  if [[ -f "$PID_FILE" ]]; then
    pid="$(tr -d '[:space:]' < "$PID_FILE")"
    if pid_alive "$pid"; then echo "$pid"; return 0; fi
  fi
  # The pid file is missing or stale (a failed `tasklist` once made us delete it while the app ran:
  # BUG-028). If our war is still listening on the port, adopt it again.
  if pid="$(listening_baseline_pid)"; then echo "$pid" > "$PID_FILE"; echo "$pid"; return 0; fi
  rm -f "$PID_FILE"; return 1
}

build() {
  local commit
  if ! commit="$(git -C "$ROOT" rev-parse --verify --quiet "$REF^{commit}")"; then
    echo "Git ref '$REF' not found. The baseline tag is created in slice W1.S2 (see docs/devlog.md)." >&2
    exit 1
  fi
  if running_pid >/dev/null; then echo "Baseline is running; stop it first ($0 stop)." >&2; exit 1; fi

  mkdir -p "$WORK"
  rm -rf "$SRC" && mkdir -p "$SRC"
  git -C "$ROOT" archive "$commit" | tar -x -C "$SRC"

  echo "Building $REF (${commit:0:7}) with the pinned Maven wrapper..."
  "$ROOT/mvnw" -q -B -f "$SRC/pom.xml" package -DskipTests
  cp "$SRC/target/bugzooky-boot.war" "$WAR"
  echo "$REF $commit" > "$REF_FILE"
  echo "Built baseline: $WAR"
}

port_in_use() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }

start() {
  local pid
  if pid="$(running_pid)"; then echo "Baseline already running (pid $pid) at $URL"; return; fi
  if port_in_use "$PORT"; then echo "Port $PORT is already in use. Set BASELINE_PORT." >&2; exit 1; fi
  [[ -f "$WAR" ]] || build

  # stdin/stdout/stderr all detached from the caller, so callers that pipe this script never hang.
  nohup java -jar "$WAR" "--server.port=$PORT" </dev/null >"$LOG" 2>&1 &
  pid=$!
  if is_msys; then pid="$(cat "/proc/$pid/winpid")"; fi
  echo "$pid" > "$PID_FILE"

  for ((i = 0; i < TIMEOUT * 2; i++)); do
    if ! pid_alive "$pid"; then echo "Baseline exited during startup. See $LOG" >&2; exit 1; fi
    if [[ "$(curl -s -L -o /dev/null -w '%{http_code}' "$URL" || true)" == "200" ]]; then
      echo "Baseline $(cat "$REF_FILE") running (pid $pid) at $URL"
      return
    fi
    sleep 0.5
  done
  echo "Baseline did not answer on $URL within ${TIMEOUT}s. See $LOG" >&2
  exit 1
}

stop() {
  local pid
  if ! pid="$(running_pid)"; then echo "Baseline is not running."; return; fi
  pid_kill "$pid" && rm -f "$PID_FILE"
  echo "Stopped baseline (pid $pid)."
}

status() {
  local pid
  echo "Baseline build: $( [[ -f "$REF_FILE" ]] && cat "$REF_FILE" || echo 'not built')"
  if pid="$(running_pid)"; then echo "Baseline app:   running (pid $pid) at $URL"; else echo "Baseline app:   stopped"; fi
}

case "${1:-status}" in
  build)  build ;;
  start)  start ;;
  stop)   stop ;;
  status) status ;;
  run)    [[ -f "$WAR" ]] || build; exec java -jar "$WAR" "--server.port=$PORT" ;;
  *)      echo "Usage: $0 {build|start|stop|status|run}" >&2; exit 2 ;;
esac
