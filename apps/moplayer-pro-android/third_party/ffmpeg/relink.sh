#!/usr/bin/env bash
# Relink an extracted source/relink bundle after rebuilding its FFmpeg static libraries.
set -euo pipefail
BUNDLE="${1:?Usage: relink.sh /path/to/extracted-source-bundle ABI}"
ABI="${2:?Specify armeabi-v7a, arm64-v8a, x86, or x86_64}"
: "${NDK_PATH:?Set NDK_PATH to Android NDK r28c}"
TOOLCHAIN="$NDK_PATH/toolchains/llvm/prebuilt/linux-x86_64/bin"
case "$ABI" in
  armeabi-v7a) TARGET=armv7a-linux-androideabi23 ;;
  arm64-v8a) TARGET=aarch64-linux-android23 ;;
  x86) TARGET=i686-linux-android23 ;;
  x86_64) TARGET=x86_64-linux-android23 ;;
  *) echo 'Unsupported ABI' >&2; exit 2 ;;
esac
cd "$BUNDLE/native/$ABI"
"$TOOLCHAIN/$TARGET-clang++" -nostdlib++ -shared -Wl,-soname,libffmpegJNI.so \
  -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 -Wl,-z,relro,-z,now \
  -Wl,--exclude-libs,ALL -Wl,--undefined=avcodec_license -Wl,--undefined=avcodec_configuration \
  -Wl,--no-undefined -Wl,-Bsymbolic ffmpeg_jni.o -Wl,--start-group \
  libswresample/libswresample.a libavcodec/libavcodec.a libavutil/libavutil.a \
  -Wl,--end-group -landroid -llog -lm -lz -o libffmpegJNI.relinked.so
"$TOOLCHAIN/llvm-strip" --strip-debug -o libffmpegJNI.so libffmpegJNI.relinked.so
echo "$BUNDLE/native/$ABI/libffmpegJNI.so"
