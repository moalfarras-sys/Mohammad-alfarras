#!/usr/bin/env bash
# Rebuild the dynamically linked LibVLC dependency, not the MoPlayer application.
set -euo pipefail
recipe_dir=$(cd -- "$(dirname -- "$0")" && pwd)
source_dir=${1:?Usage: build.sh /absolute/extracted-source-bundle /absolute/new-build-directory [ABI]}
work_dir=${2:?Provide a new absolute build directory without spaces}
abi=${3:-all}
case "$work_dir" in /*) ;; *) echo 'Build directory must be absolute' >&2; exit 1;; esac
case "$work_dir" in *' '*) echo 'Native build tools require a path without spaces' >&2; exit 1;; esac
: "${ANDROID_SDK:?Set ANDROID_SDK to an installed Android SDK}"
: "${NDK_64:?Set NDK_64 to Android NDK r28c (28.2.13676358)}"
: "${NDK_32:?Set NDK_32 to Android NDK r21e (21.4.7075529)}"
test ! -e "$work_dir" || { echo 'Refusing to overwrite an existing build directory' >&2; exit 1; }
(cd "$source_dir" && sha256sum -c SHA256SUMS >/dev/null)
mkdir -p "$work_dir"
tar -xzf "$source_dir/source/libvlcjni.tar.gz" -C "$work_dir"
tar -xzf "$source_dir/source/vlc-patched.tar.gz" -C "$work_dir/libvlcjni"
tar -xzf "$source_dir/source/git-metadata.tar.gz" -C "$work_dir"
git -C "$work_dir/libvlcjni" read-tree HEAD
git -C "$work_dir/libvlcjni/vlc" read-tree HEAD
test "$(git -C "$work_dir/libvlcjni" rev-parse HEAD)" = c0cc8ce6443dcb09be9b43c7b7a3ed01e33cb3ac
test "$(git -C "$work_dir/libvlcjni/vlc" rev-parse 'HEAD^{tree}')" = dffb2ede84c6242a95a6830b84015ecd2f979d9a
git -C "$work_dir/libvlcjni" apply "$recipe_dir/exclude-gpl-modules.patch"
mkdir -p "$work_dir/libvlcjni/vlc/contrib/tarballs"
cp "$source_dir/contrib/"* "$work_dir/libvlcjni/vlc/contrib/tarballs/"
cp "$source_dir/tools/"* "$work_dir/libvlcjni/vlc/extras/tools/"
if [ "$abi" = all ]; then
    abis=(arm64-v8a armeabi-v7a x86_64 x86)
else
    case "$abi" in arm64-v8a|armeabi-v7a|x86_64|x86) abis=("$abi");; *) echo 'Unknown ABI' >&2; exit 1;; esac
fi
for current_abi in "${abis[@]}"; do
    case "$current_abi" in arm64-v8a|x86_64) ndk_dir=$NDK_64;; *) ndk_dir=$NDK_32;; esac
    (cd "$work_dir/libvlcjni" && ANDROID_NDK="$ndk_dir" MAKEFLAGS="${MAKEFLAGS:--j2}" \
        sh buildsystem/compile-libvlc.sh -a "$current_abi" --license a --release) \
        >"$work_dir/build-$current_abi.log" 2>&1
done
if [ "$abi" = all ]; then
    python3 "$recipe_dir/package-aar.py" "$work_dir/libvlcjni" "$work_dir/libvlc-moplayer-lgpl-3.7.6.aar" \
        "$NDK_64/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
fi
echo "Build output: $work_dir"
