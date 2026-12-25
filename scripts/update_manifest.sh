#!/usr/bin/env bash
set -euo pipefail

# Helper script to generate/update root update.json from a built APK and download URL.
# Used both by .github/workflows/release-apk.yml and by collaborators releasing manually.

VERSION_CODE=""
VERSION_NAME=""
APK_PATH=""
APK_URL=""
FALLBACK_URL=""
NOTES_FILE=""
OUTPUT_PATH="update.json"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --version-code) VERSION_CODE="$2"; shift 2 ;;
    --version-name) VERSION_NAME="$2"; shift 2 ;;
    --apk)          APK_PATH="$2"; shift 2 ;;
    --apk-url)      APK_URL="$2"; shift 2 ;;
    --fallback-url) FALLBACK_URL="$2"; shift 2 ;;
    --notes-file)   NOTES_FILE="$2"; shift 2 ;;
    --output)       OUTPUT_PATH="$2"; shift 2 ;;
    *)
      echo "Unknown argument: $1" >&2
      exit 1
      ;;
  esac
done

if [[ -z "$APK_PATH" || ! -f "$APK_PATH" ]]; then
  echo "Error: --apk must point to an existing APK file." >&2
  exit 1
fi
if [[ -z "$APK_URL" ]]; then
  echo "Error: --apk-url is required." >&2
  exit 1
fi

if [[ -z "$VERSION_CODE" ]]; then
  VERSION_CODE=$(grep -E 'versionCode\s*=' app/build.gradle.kts | head -n1 | grep -oE '[0-9]+')
fi
if [[ -z "$VERSION_NAME" ]]; then
  VERSION_NAME=$(grep -E 'versionName\s*=' app/build.gradle.kts | head -n1 | sed -E 's/.*"([^"]+)".*/\1/')
fi
if [[ -z "$FALLBACK_URL" ]]; then
  FALLBACK_URL="https://github.com/chanamolu9/zenith-launcher/releases/tag/v${VERSION_NAME}"
fi

SHA256=$(sha256sum "$APK_PATH" | awk '{print $1}')
FILE_SIZE=$(stat -c%s "$APK_PATH")
PUBLISHED_AT=$(date -u +"%Y-%m-%dT%H:%M:%SZ")

python3 - "$OUTPUT_PATH" "$VERSION_CODE" "$VERSION_NAME" "$APK_URL" "$FALLBACK_URL" "$SHA256" "$FILE_SIZE" "$PUBLISHED_AT" "$NOTES_FILE" <<'PY'
import json
import sys

(
    output_path,
    version_code,
    version_name,
    apk_url,
    fallback_url,
    sha256,
    file_size,
    published_at,
    notes_file,
) = sys.argv[1:10]

changelog = []
if notes_file:
    try:
        with open(notes_file, "r", encoding="utf-8") as fh:
            for raw in fh:
                line = raw.strip().lstrip("-*• ").strip()
                if line:
                    changelog.append(line)
    except FileNotFoundError:
        pass

if not changelog:
    changelog = [f"Zenith Launcher v{version_name} update"]

payload = {
    "versionCode": int(version_code),
    "versionName": version_name,
    "apkUrl": apk_url,
    "fallbackWebUrl": fallback_url,
    "sha256": sha256,
    "fileSizeBytes": int(file_size),
    "publishedAt": published_at,
    "changelog": changelog[:8],
}

with open(output_path, "w", encoding="utf-8") as out:
    json.dump(payload, out, indent=2)
    out.write("\n")

print(f"Wrote {output_path} for v{version_name} (code {version_code}, sha256={sha256[:12]}..., {file_size} bytes)")
PY
