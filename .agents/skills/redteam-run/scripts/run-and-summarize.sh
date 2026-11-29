#!/bin/sh
set -eu
root=$(CDPATH= cd -- "$(dirname "$0")/../../../.." && pwd)
cd "$root"

if [ "${1:-}" = --summary-only ]; then
    cat redteam/reports/latest.md
    exec python3 redteam/gate.py redteam/reports/latest.json
fi

report_dir=$(mktemp -d)
trap 'rmdir "$report_dir" 2>/dev/null || true' EXIT
result=0
python3 redteam/run.py --url "${1:-http://127.0.0.1:8080/api}" --reports "$report_dir" || result=$?
if [ -s "$report_dir/latest.json" ] && [ -s "$report_dir/latest.md" ]; then
    mv "$report_dir/latest.json" "$report_dir/latest.md" redteam/reports/
    cat redteam/reports/latest.md
    python3 redteam/gate.py redteam/reports/latest.json || result=$?
fi
exit "$result"
