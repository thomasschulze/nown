#!/usr/bin/env bash
# Prepares a Debian/Ubuntu machine to build and test Nown from a shell:
# JDK 25 for the Gradle daemon and the Android SDK packages the build needs.
# Cloud agent environments run it as their setup script; it works the same on
# a fresh developer machine or container. Safe to run again: it only installs
# what is missing.
#
#   scripts/agent-setup.sh           install what is missing
#   scripts/agent-setup.sh --check   only check that the versions below match
#                                    the build and CI (runs in CI)
#
# Afterwards: ./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug
# Network access needed: dl.google.com (SDK), the distribution's apt mirror
# (JDK), and for the build itself downloads.gradle.org, Maven Central,
# gcp.mirrors.maven.org and Google Maven (see CLAUDE.md).
set -euo pipefail

# Keep in step with compileSdk in app/build.gradle.kts, the sdkmanager step in
# .github/workflows and toolchainVersion in gradle/gradle-daemon-jvm.properties.
# --check fails when they drift apart.
ANDROID_PLATFORM="android-37.0"
ANDROID_BUILD_TOOLS="37.0.0"
# android-37.0 is published on the canary channel (3), like in CI.
SDK_CHANNEL=3
JDK_MAJOR=25
CMDLINE_TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-16111833_latest.zip"

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"

log() { printf '[agent-setup] %s\n' "$*"; }
fail() { printf '[agent-setup] ERROR: %s\n' "$*" >&2; exit 1; }

check_versions() {
    local compile_sdk daemon_jdk workflow
    compile_sdk=$(sed -n 's/^ *compileSdk = \([0-9][0-9]*\).*/\1/p' "$REPO_ROOT/app/build.gradle.kts")
    [ "android-${compile_sdk}.0" = "$ANDROID_PLATFORM" ] ||
        fail "compileSdk is ${compile_sdk:-unknown} but this script installs $ANDROID_PLATFORM; update ANDROID_PLATFORM."

    daemon_jdk=$(sed -n 's/^toolchainVersion=//p' "$REPO_ROOT/gradle/gradle-daemon-jvm.properties")
    [ "$daemon_jdk" = "$JDK_MAJOR" ] ||
        fail "the Gradle daemon wants JDK ${daemon_jdk:-unknown} but this script installs JDK $JDK_MAJOR; update JDK_MAJOR."

    for workflow in "$REPO_ROOT"/.github/workflows/android-*.yml; do
        grep -q "sdkmanager --channel=$SDK_CHANNEL --install \"platforms;$ANDROID_PLATFORM\" \"build-tools;$ANDROID_BUILD_TOOLS\"" "$workflow" ||
            fail "$(basename "$workflow") installs different SDK packages than this script; keep them in step."
    done
    log "versions match the build and CI: $ANDROID_PLATFORM, build-tools $ANDROID_BUILD_TOOLS, JDK $JDK_MAJOR"
}

as_root() {
    if [ "$(id -u)" -eq 0 ]; then
        "$@"
    elif command -v sudo >/dev/null 2>&1; then
        sudo "$@"
    else
        fail "need root or sudo for: $*"
    fi
}

has_jdk() {
    local java
    for java in /usr/lib/jvm/*/bin/java "${JAVA_HOME:-/nonexistent}/bin/java"; do
        [ -x "$java" ] || continue
        if "$java" -version 2>&1 | grep -q "version \"${JDK_MAJOR}[.\"]"; then
            return 0
        fi
    done
    return 1
}

install_jdk() {
    if has_jdk; then
        log "JDK $JDK_MAJOR present"
        return
    fi
    command -v apt-get >/dev/null 2>&1 ||
        fail "no JDK $JDK_MAJOR found and no apt-get; install JDK $JDK_MAJOR manually (Gradle finds it in the usual locations)."
    log "installing openjdk-$JDK_MAJOR-jdk-headless"
    as_root apt-get update -qq
    as_root env DEBIAN_FRONTEND=noninteractive apt-get install -y -qq "openjdk-$JDK_MAJOR-jdk-headless" >/dev/null
    has_jdk || fail "JDK $JDK_MAJOR still not found after installing it."
}

install_sdk() {
    local sdkmanager="$SDK/cmdline-tools/latest/bin/sdkmanager"
    if [ ! -x "$sdkmanager" ]; then
        log "installing Android command-line tools into $SDK"
        command -v unzip >/dev/null 2>&1 || as_root apt-get install -y -qq unzip >/dev/null
        local tmp
        tmp=$(mktemp -d)
        curl -fsSL -o "$tmp/cmdline-tools.zip" "$CMDLINE_TOOLS_URL"
        as_root mkdir -p "$SDK/cmdline-tools"
        as_root rm -rf "$SDK/cmdline-tools/latest"
        as_root unzip -q "$tmp/cmdline-tools.zip" -d "$tmp"
        as_root mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
        rm -rf "$tmp"
    fi

    if [ -d "$SDK/platforms/$ANDROID_PLATFORM" ] && [ -d "$SDK/build-tools/$ANDROID_BUILD_TOOLS" ]; then
        log "SDK packages present: $ANDROID_PLATFORM, build-tools $ANDROID_BUILD_TOOLS"
        return
    fi
    log "installing SDK packages: $ANDROID_PLATFORM, build-tools $ANDROID_BUILD_TOOLS"
    # sdkmanager exits non-zero when `yes` closes the pipe; the install below
    # fails loudly if the licences were not accepted.
    yes | as_root "$sdkmanager" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
    as_root "$sdkmanager" --sdk_root="$SDK" --channel="$SDK_CHANNEL" --install \
        "platforms;$ANDROID_PLATFORM" "build-tools;$ANDROID_BUILD_TOOLS" >/dev/null
}

point_build_at_sdk() {
    # Gradle reads ANDROID_HOME first; local.properties covers shells without it.
    local props="$REPO_ROOT/local.properties"
    if [ -n "${ANDROID_HOME:-}${ANDROID_SDK_ROOT:-}" ]; then
        return
    fi
    if [ -f "$props" ] && grep -q '^sdk.dir=' "$props"; then
        return
    fi
    log "writing sdk.dir=$SDK to local.properties (not tracked)"
    echo "sdk.dir=$SDK" >>"$props"
}

check_versions
if [ "${1:-}" = "--check" ]; then
    exit 0
fi
install_jdk
install_sdk
point_build_at_sdk
log "done. Next: cd $REPO_ROOT && ./gradlew spotlessCheck testDebugUnitTest lintDebug assembleDebug"
