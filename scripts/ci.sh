#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"

cd "${ROOT_DIR}"

if [ -n "${JAVA_HOME:-}" ]; then
    echo "Using existing JAVA_HOME: ${JAVA_HOME}"
elif [ -d "/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home" ]; then
    export JAVA_HOME="/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home"
    echo "Set JAVA_HOME to: ${JAVA_HOME}"
fi

echo "Running CI build: ./gradlew build"
./gradlew build --stacktrace
