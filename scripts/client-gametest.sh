#!/usr/bin/env bash
# In-game client gametests (needs a display; not part of ci.sh).
# Usage: scripts/client-gametest.sh [ichunutil|hats|tabula] [extra gradle args]   (default: ichunutil)
# Screenshots: <module>/build/run/clientGameTest/screenshots/
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home}"
module=ichunutil
case "${1:-}" in
    ichunutil|hats|tabula) module="$1"; shift ;;
esac
./gradlew ":${module}:runClientGameTest" "$@"
