#!/usr/bin/env bash
# Raise or clear the alert for the scheduled production smoke checks (W9.S7).
#
# The alert is a GitHub issue labelled production-smoke, so whoever watches the repository is told by
# GitHub, and optionally a message to a chat webhook (ALERT_WEBHOOK_URL, a Slack-style {"text": ...}).
#   failed: opens the issue with the checks' output, unless one is already open (one issue and one
#           message for one outage; the workflow's runs show how long it lasted).
#   passed: if the issue is open, says the checks pass again and closes it. Otherwise does nothing.
#
# Usage: scripts/smoke-alert.sh failed|passed BASE_URL [SMOKE_OUTPUT_FILE]
# Needs: gh, logged in (GH_TOKEN in CI) with the repository known (GH_REPO, or run inside the clone).
#        RUN_URL, if set, is linked as the run to look at.
set -euo pipefail

LABEL="production-smoke"
TITLE="Production smoke checks are failing"

usage() {
  echo "Usage: scripts/smoke-alert.sh failed|passed BASE_URL [SMOKE_OUTPUT_FILE]"
  exit 2
}

[ $# -ge 2 ] || usage
outcome="$1"
url="$2"
log="${3:-}"
case "$outcome" in failed | passed) ;; *) usage ;; esac

now="$(date -u '+%Y-%m-%d %H:%M UTC')"
run="${RUN_URL:-}"

# A Slack-style webhook, if one is set. A webhook that fails must not hide the issue, so it only warns.
notify() {
  [ -n "${ALERT_WEBHOOK_URL:-}" ] || return 0
  local text="${1//\\/\\\\}"
  text="${text//\"/\\\"}"
  curl -fsS --max-time 20 -X POST -H "Content-Type: application/json" \
    --data "{\"text\": \"$text\"}" "$ALERT_WEBHOOK_URL" > /dev/null || echo "The webhook did not take the message."
}

open_issue="$(gh issue list --label "$LABEL" --state open --limit 1 --json number --jq '.[0].number // empty' | tr -d '\r\n ')"

if [ "$outcome" = passed ]; then
  if [ -z "$open_issue" ]; then
    echo "The checks pass and no alert is open."
    exit 0
  fi
  message="The smoke checks against $url are passing again ($now)."
  gh issue close "$open_issue" --comment "$message${run:+ Run: $run}"
  notify "$message"
  echo "Closed #$open_issue."
  exit 0
fi

if [ -n "$open_issue" ]; then
  echo "The checks still fail; #$open_issue is already open, so nothing is added."
  exit 0
fi

body="$(mktemp)"
trap 'rm -f "$body"' EXIT
{
  echo "The scheduled read-only smoke checks against $url failed at $now, twice in a row."
  echo
  [ -z "$run" ] || { echo "Run: $run"; echo; }
  if [ -n "$log" ] && [ -s "$log" ]; then
    echo '```'
    tail -n 40 "$log"
    echo '```'
  else
    echo "No output was kept: see the run."
  fi
  echo
  echo "This issue closes itself when the checks next pass. What each check does: docs/quality-strategy.md, section 5."
} > "$body"

gh label create "$LABEL" --color B60205 --description "The scheduled smoke checks against production failed" --force > /dev/null
gh issue create --title "$TITLE" --label "$LABEL" --body-file "$body"
notify "$TITLE: $url ($now).${run:+ Run: $run}"
