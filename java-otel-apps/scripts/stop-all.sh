#!/usr/bin/env bash
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PIDS_FILE="${SCRIPT_DIR}/../.pids/all.pids"

if [ ! -f "$PIDS_FILE" ]; then
    echo "No PID file found. Services may not be running."
    exit 0
fi

while IFS= read -r pid; do
    if kill -0 "$pid" 2>/dev/null; then
        echo "Stopping PID $pid..."
        kill "$pid"
    else
        echo "PID $pid is not running."
    fi
done < "$PIDS_FILE"

rm -f "$PIDS_FILE"
echo "Done."
