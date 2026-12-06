#!/usr/bin/env bash
# Rebuild the vendored audio AAR in a disposable, space-free directory.
set -euo pipefail
RECIPE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
PRO_ROOT="$(cd -- "$RECIPE/../.." && pwd)"
WORK="${1:?Usage: build.sh /absolute/path/without-spaces [extracted-source-bundle]}"
[[ "$WORK" = /* && "$WORK" != *' '* ]] || { echo 'Build directory must be absolute and contain no spaces' >&2; exit 2; }
: "${ANDROID_HOME:?Set ANDROID_HOME to an Android SDK with platform 36}"
: "${NDK_PATH:=$ANDROID_HOME/ndk/28.2.13676358}"
export NDK_PATH
# Android Gradle rejects inconsistent SDK variables. Use its recommended variable.
unset ANDROID_SDK_ROOT
mkdir -p "$WORK/sources"
cp "$RECIPE/build-native.sh" "$WORK/build-native.sh"
cp -R "$RECIPE/aar-project" "$WORK/"

if [[ -n "${2:-}" ]]; then
  SOURCE_BUNDLE="$(cd -- "$2" && pwd)"
  (cd "$SOURCE_BUNDLE" && sha256sum --check SOURCE_FILES.sha256)
  cp -R "$SOURCE_BUNDLE/sources/ffmpeg" "$WORK/sources/"
  cp -R "$SOURCE_BUNDLE/sources/media3" "$WORK/sources/"
else
  if [[ ! -d "$WORK/sources/ffmpeg/.git" ]]; then
    git clone --depth 1 --branch n6.1.6 https://github.com/FFmpeg/FFmpeg.git "$WORK/sources/ffmpeg"
  fi
  if [[ ! -d "$WORK/sources/media3/.git" ]]; then
    git clone --depth 1 --branch 1.11.1 --filter=blob:none --sparse https://github.com/androidx/media.git "$WORK/sources/media3"
    git -C "$WORK/sources/media3" sparse-checkout set libraries/decoder_ffmpeg
  fi
  git -C "$WORK/sources/ffmpeg" diff --exit-code
  git -C "$WORK/sources/media3" diff --exit-code
fi

# The exact source archive already includes this Apache-licensed JNI correction.
# Fresh upstream checkouts need it applied before the native wrapper is compiled.
if ! patch --directory="$WORK/sources/media3" -p1 --reverse --dry-run < "$RECIPE/truehd-layout.patch" >/dev/null 2>&1; then
  patch --directory="$WORK/sources/media3" -p1 --forward < "$RECIPE/truehd-layout.patch"
fi
bash "$WORK/build-native.sh"
if [[ -n "${GRADLE_BIN:-}" ]]; then
  "$GRADLE_BIN" -p "$WORK/aar-project" bundleReleaseAar --no-daemon --max-workers="${BUILD_JOBS:-2}"
else
  sh "$PRO_ROOT/gradlew" -p "$WORK/aar-project" bundleReleaseAar --no-daemon --max-workers="${BUILD_JOBS:-2}"
fi
echo "AAR: $WORK/aar-project/build/outputs/aar/moplayer-media3-ffmpeg-lgpl-release.aar"
echo 'Compare extracted native libraries/configuration and run the app decoder instrumentation before replacement.'
