#!/usr/bin/env bash
# Run the same complete Gradle validation task list locally and in Android CI.
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$REPO_ROOT"

echo "[agent-check] Running format, unit-test, lint and build checks"
./gradlew \
    spotlessCheck \
    testDebugUnitTest \
    lintDebug \
    assembleDebug \
    assembleRelease \
    bundleRelease \
    --stacktrace
