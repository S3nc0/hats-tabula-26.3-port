#!/usr/bin/env bash
# In-game client gametests (needs a display; not part of ci.sh). Screenshots: ichunutil/build/run/clientGameTest/screenshots/
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home}"
./gradlew :ichunutil:runClientGameTest "$@"
