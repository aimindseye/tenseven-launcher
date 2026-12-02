#!/usr/bin/env bash
# Build, verify and package a signed release of TenSeven Launcher and its companion apps.
#
#   bash tools/build-release.sh KEYSTORE ALIAS VERSION [VERSION_CODE]
#   bash tools/build-release.sh VERSION [VERSION_CODE]        (key from keystore.properties or TENSEVEN_* variables)
#
# VERSION is MAJOR.MINOR.PATCH, for example 1.0.1. VERSION_CODE defaults to MAJOR*10000 + MINOR*100 + PATCH
# (1.0.1 -> 10001); it must be higher than any code already published. The passwords come from
# TENSEVEN_KEYSTORE_PASSWORD and TENSEVEN_KEY_PASSWORD, or are asked for. The key password defaults to the
# keystore password. Nothing is written to the repository.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

usage() {
  sed -n '4,5p' "$0" | sed 's/^# *//' >&2
  exit 2
}

if [[ $# -ge 3 ]]; then
  export TENSEVEN_KEYSTORE="$1" TENSEVEN_KEY_ALIAS="$2"
  shift 2
fi
[[ $# -ge 1 && $# -le 2 ]] || usage
version="$1"
[[ "$version" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]] || { echo "ERROR: VERSION must look like 1.0.1, not '$version'." >&2; exit 2; }
code="${2:-$((BASH_REMATCH[1] * 10000 + BASH_REMATCH[2] * 100 + BASH_REMATCH[3]))}"
[[ "$code" =~ ^[0-9]+$ && "$code" -gt 18 ]] || { echo "ERROR: VERSION_CODE must be a number above 18 (1.0.0)." >&2; exit 2; }

if [[ ! -f keystore.properties ]]; then
  [[ -n "${TENSEVEN_KEYSTORE:-}" && -n "${TENSEVEN_KEY_ALIAS:-}" ]] || usage
  [[ -f "$TENSEVEN_KEYSTORE" ]] || { echo "ERROR: keystore not found: $TENSEVEN_KEYSTORE" >&2; exit 2; }
  if [[ -z "${TENSEVEN_KEYSTORE_PASSWORD:-}" ]]; then
    read -r -s -p "Keystore password: " TENSEVEN_KEYSTORE_PASSWORD
    echo
  fi
  export TENSEVEN_KEYSTORE_PASSWORD
  export TENSEVEN_KEY_PASSWORD="${TENSEVEN_KEY_PASSWORD:-$TENSEVEN_KEYSTORE_PASSWORD}"
fi

if ! git diff --quiet || ! git diff --cached --quiet; then
  echo "ERROR: Commit tracked source changes before packaging a release." >&2
  exit 2
fi

companions=(phone calendar notes tasks media compass)
tasks=(:app:verifyRegisteredReleaseKey :app:testDebugUnitTest :app:assembleRelease :app:lintRelease)
for module in "${companions[@]}"; do tasks+=(":$module:testDebugUnitTest" ":$module:assembleRelease"); done
./gradlew --no-daemon -Ptenseven.versionName="$version" -Ptenseven.versionCode="$code" "${tasks[@]}"

out="${TENSEVEN_RELEASE_DIR:-$HOME/Downloads/tenseven-release/$version}"
mkdir -p "$out"

launcher="app/build/outputs/apk/release/Tenseven-Launcher-release.apk"
EXPECTED_VERSION_NAME="$version" EXPECTED_VERSION_CODE="$code" bash tools/verify-release-apks.sh "$launcher"
cp "$launcher" "$out/TenSeven-Launcher-$version.apk"

for module in "${companions[@]}"; do
  apk="$(ls "$module"/build/outputs/apk/release/*-release.apk)"
  name="$(tr '[:lower:]' '[:upper:]' <<< "${module:0:1}")${module:1}"
  EXPECTED_VERSION_NAME="$version" EXPECTED_VERSION_CODE="$code" \
    bash tools/verify-release-apks.sh --companion "io.github.aimindseye.tenseven.$module" "$apk"
  cp "$apk" "$out/TenSeven-$name-$version.apk"
done

if [[ -f "docs/releases/$version.md" ]]; then
  cp "docs/releases/$version.md" "$out/RELEASE_NOTES.md"
else
  echo "NOTE: docs/releases/$version.md does not exist; no release notes copied."
fi
git rev-parse HEAD > "$out/SOURCE_COMMIT.txt"
(cd "$out" && shasum -a 256 TenSeven-*-"$version".apk > SHA256SUMS)
printf 'Signed APKs (version %s, code %s): %s\nSource commit: %s\n' "$version" "$code" "$out" "$(git rev-parse HEAD)"
echo "Install the launcher first: adb install -r \"$out/TenSeven-Launcher-$version.apk\""
