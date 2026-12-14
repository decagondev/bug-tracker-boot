#!/usr/bin/env bash
# Run the ten smoke checks against any running Bugzooky instance.
#
# Runs RemoteSmokeTest (src/test/java/.../smoke) against BASE_URL, the app's context root, and prints
# one line per check (docs/quality-strategy.md section 5). Exits 0 only if every check passed.
#
# The checks log in through the REST API as the seed user scooby, or as the account SMOKE_USERNAME and
# SMOKE_PASSWORD name (production has no seed user). S7 edits the first bug and restores it; S8 adds a
# small attachment to it. --read-only skips S7 and S8 and accepts an instance with no bugs yet.
#
# Usage: scripts/smoke.sh [BASE_URL] [--read-only]
#        BASE_URL defaults to http://localhost:8080/examples
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REPORT="$ROOT/target/surefire-reports/TEST-com.legacytonew.bugzooky.smoke.RemoteSmokeTest.xml"
BASE_URL="http://localhost:8080/examples"
READ_ONLY=false
for arg in "$@"; do
  case "$arg" in
    --read-only) READ_ONLY=true ;;
    -h | --help) sed -n '2,11p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) BASE_URL="$arg" ;;
  esac
done
BASE_URL="${BASE_URL%/}"

if ! curl -s -o /dev/null --max-time 10 "$BASE_URL/"; then
  echo "Nothing answers at $BASE_URL."
  exit 2
fi

rm -f "$REPORT"
mode=$([ "$READ_ONLY" = true ] && echo read-only || echo read-write)
echo "Smoke checks against $BASE_URL ($mode)"

set +e
output="$("$ROOT/mvnw" -q -B -f "$ROOT/pom.xml" test -Dtest=RemoteSmokeTest \
  "-Dsmoke.baseUrl=$BASE_URL" "-Dsmoke.readOnly=$READ_ONLY" 2>&1)"
status=$?
set -e

if [ ! -f "$REPORT" ]; then
  echo "$output" | tail -30
  echo "The smoke tests did not run (build failure?)."
  exit 1
fi

# One line per <testcase>, then the reason under each failed one (from the failure's message).
tr -d '\r' < "$REPORT" | awk '
  function flush() {
    if (name == "") return
    printf "  %s  %6.2fs  %s\n", st, t, name
    if (why != "") printf "          %s\n", substr(why, 1, 300)
    name = ""
  }
  function decode(s) {
    gsub(/&#10;|&#13;/, " ", s); gsub(/&quot;/, "\"", s); gsub(/&apos;/, "\047", s)
    gsub(/&lt;/, "<", s); gsub(/&gt;/, ">", s); gsub(/&amp;/, "\\&", s); gsub(/  +/, " ", s)
    return s
  }
  /<testcase / {
    flush(); n++
    match($0, /name="[^"]*"/); name = substr($0, RSTART + 6, RLENGTH - 7)
    match($0, /time="[^"]*"/); t = substr($0, RSTART + 6, RLENGTH - 7); total += t
    st = "ok  "; why = ""
    if ($0 ~ /\/>[[:space:]]*$/) flush()
  }
  /<failure|<error/ {
    st = "FAIL"; fails++
    if (match($0, /message="[^"]*"/)) why = decode(substr($0, RSTART + 9, RLENGTH - 10))
  }
  /<skipped/ { st = "skip"; skips++ }
  /<\/testsuite>/ {
    flush()
    printf "%d checks, %d failed, %d skipped, %.1fs in checks\n", n, fails, skips, total
  }
'
exit $status
