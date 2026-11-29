#!/bin/sh
set -eu
if [ "$#" -ne 1 ]; then
    echo "Usage: scripts/smoke-test.sh BASE_URL" >&2
    exit 2
fi
exec python3 "$(dirname "$0")/demo-api.py" smoke "$1"
