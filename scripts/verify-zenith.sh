#!/usr/bin/env bash
# Unified verification harness for Zenith Launcher (usable by developers, Devin, or CI).
# Runs: unit + Robolectric Compose UI smoke tests, Android Lint, and debug APK build.
# Optional: pass `--install` to install onto a connected Pixel/emulator via adb.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

cd "$REPO_ROOT"

echo "=== [1/3] Running JVM & Robolectric Interactive Compose Tests ==="
./gradlew :app:testDebugUnitTest --no-daemon

echo "=== [2/3] Running Android Lint ==="
./gradlew :app:lintDebug --no-daemon

echo "=== [3/3] Assembling Debug APK ==="
./gradlew :app:assembleDebug --no-daemon

python3 -c '
import glob, xml.etree.ElementTree as ET
files = sorted(glob.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml"))
total = fails = errs = 0
for f in files:
    r = ET.parse(f).getroot()
    t, fa, e = int(r.attrib["tests"]), int(r.attrib["failures"]), int(r.attrib["errors"])
    total += t; fails += fa; errs += e
print(f"TEST SUMMARY: {len(files)} suites, {total} tests, {fails} failures, {errs} errors")
'

if [[ "${1:-}" == "--install" ]]; then
  echo "=== Installing onto connected device/emulator ==="
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb shell am start -n io.github.chanamolu9.zenithlauncher.debug/com.zenith.launcher.MainActivity
fi
