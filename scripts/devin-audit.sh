#!/usr/bin/env bash
set -euo pipefail

# One-command full audit runner for Devin (and local developers).
# Works headlessly on Linux or macOS without needing a physical phone or emulator.
# Optional flag: --emulator  (checks adb devices and installs debug APK if one is connected)

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

# Auto-detect JAVA_HOME & ANDROID_HOME across macOS (Homebrew) and Linux
if [[ -z "${JAVA_HOME:-}" ]]; then
  if [[ -d "/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home" ]]; then
    export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
  elif command -v java >/dev/null 2>&1; then
    JAVA_BIN="$(command -v java)"
    export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$JAVA_BIN" 2>/dev/null || echo "$JAVA_BIN")")")"
  fi
fi

if [[ -z "${ANDROID_HOME:-}" ]]; then
  for cand in "$HOME/Library/Android/sdk" "$HOME/Android/Sdk" "/usr/local/lib/android/sdk" "/opt/android-sdk"; do
    if [[ -d "$cand" ]]; then
      export ANDROID_HOME="$cand"
      break
    fi
  done
fi
export ANDROID_SDK_ROOT="${ANDROID_HOME:-}"

echo "========================================================"
echo "Zenith Launcher — Devin Audit & Test Harness"
echo "  JAVA_HOME:    ${JAVA_HOME:-<unset>}"
echo "  ANDROID_HOME: ${ANDROID_HOME:-<unset>}"
echo "========================================================"

rm -rf build/devin-audit app/build/devin-audit
mkdir -p build/devin-audit app/build/devin-audit/screenshots

echo ""
echo "=== [1/4] Static UI, Animation & Stuck-State Audit ==="
python3 scripts/devin-ui-audit.py

echo ""
echo "=== [2/4] JVM + Robolectric + Multi-Frame Animation Audit ==="
./gradlew :app:testDebugUnitTest --no-daemon

echo ""
echo "=== [3/4] Android Lint ==="
./gradlew :app:lintDebug --no-daemon

echo ""
echo "=== [4/4] Debug APK Assembly ==="
./gradlew :app:assembleDebug --no-daemon

python3 - <<'PY'
import glob, xml.etree.ElementTree as ET
suites = glob.glob("app/build/test-results/testDebugUnitTest/TEST-*.xml")
tests = failures = errors = 0
for s in suites:
    r = ET.parse(s).getroot()
    tests += int(r.attrib.get("tests", 0))
    failures += int(r.attrib.get("failures", 0))
    errors += int(r.attrib.get("errors", 0))
print(f"TEST SUMMARY: {len(suites)} suites, {tests} tests, {failures} failures, {errors} errors")
lint_xml = "app/build/reports/lint-results-debug.xml"
try:
    root = ET.parse(lint_xml).getroot()
    errs = sum(1 for i in root.findall("issue") if i.attrib.get("severity") == "Error")
    warns = sum(1 for i in root.findall("issue") if i.attrib.get("severity") == "Warning")
    print(f"LINT SUMMARY: {errs} errors, {warns} warnings")
except Exception as e:
    print(f"LINT SUMMARY: unavailable ({e})")
PY

PNG_COUNT=$(find app/build/devin-audit/screenshots -name "*.png" 2>/dev/null | wc -l | tr -d ' ')
echo ""
echo "=== AUDIT ARTIFACTS ==="
echo "  Static UI/Animation Report: build/devin-audit/static-ui-audit.md"
echo "  Static UI/Animation JSON:   build/devin-audit/static-ui-audit.json"
echo "  Runtime Motion Telemetry:   app/build/devin-audit/runtime-audit.md"
echo "  Screenshots ($PNG_COUNT PNGs):   app/build/devin-audit/screenshots/"
echo "  Android Lint HTML Report:   app/build/reports/lint-results-debug.html"
echo "  Debug APK:                  app/build/outputs/apk/debug/app-debug.apk"

if [[ "${1:-}" == "--emulator" ]]; then
  echo ""
  echo "=== [Optional] Connected Device / Emulator Check ==="
  ADB="${ANDROID_HOME:-}/platform-tools/adb"
  if [[ -x "$ADB" ]] && "$ADB" devices | grep -q $'\tdevice$'; then
    echo "Installing debug APK and launching Zenith Launcher..."
    "$ADB" install -r app/build/outputs/apk/debug/app-debug.apk
    "$ADB" shell am start -n io.github.chanamolu9.zenithlauncher.debug/com.zenith.launcher.MainActivity
    echo "Tip: capture live screenshots with: $ADB exec-out screencap -p > live_screen.png"
    echo "Tip: inspect jank/frames with:     $ADB shell dumpsys gfxinfo io.github.chanamolu9.zenithlauncher.debug framestats"
  else
    echo "No adb device/emulator attached — headless audit complete."
  fi
fi
