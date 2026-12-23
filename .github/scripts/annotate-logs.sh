#!/usr/bin/env bash
# the ends of the given logs as annotations of the run (readable through the API without downloading the logs)
for f in "$@"; do
  [ -f "$f" ] || continue
  t=$(grep -aE 'rror|FAILED|\*\*\*|undefined|fatal|issing' "$f" | tail -25; echo ----; tail -25 "$f")
  t=$(printf '%s' "$t" | cut -c1-400 | sed -e 's/%/%25/g' | awk '{printf "%s%%0A", $0}')
  echo "::error title=$(basename "$f")::${t:0:12000}"
done
