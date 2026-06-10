#!/usr/bin/env bash
set -euo pipefail

AGENT_VERSION="2.7.0"
AGENT_JAR="opentelemetry-javaagent.jar"
AGENT_URL="https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v${AGENT_VERSION}/${AGENT_JAR}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DEST="${SCRIPT_DIR}/../${AGENT_JAR}"

if [ -f "$DEST" ]; then
    echo "OTel Java agent already present at: $DEST"
    exit 0
fi

echo "Downloading OpenTelemetry Java Agent v${AGENT_VERSION}..."
curl -L --progress-bar -o "$DEST" "$AGENT_URL"
echo "Saved to: $DEST"
