#!/usr/bin/env bash
set -euo pipefail
BASE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
NDK_PATH="${NDK_PATH:-${ANDROID_HOME:?Set ANDROID_HOME or NDK_PATH}/ndk/28.2.13676358}"
TOOLCHAIN="$NDK_PATH/toolchains/llvm/prebuilt/linux-x86_64/bin"
JOBS="${BUILD_JOBS:-2}"
FFMPEG="$BASE/sources/ffmpeg"
MEDIA3="$BASE/sources/media3"
source_commit() {
  if [[ -d "$1/.git" ]]; then git -C "$1" rev-parse HEAD
  else cat "$1/.moplayer-source-commit"; fi
}
[[ "$(source_commit "$FFMPEG")" = f1e3a2bf7a2f2cde936d1ed97f09a26853d20125 ]]
[[ "$(source_commit "$MEDIA3")" = 8c6678b657ede1e7883fc164ef73ed483c7796c3 ]]
[[ -x "$TOOLCHAIN/aarch64-linux-android23-clang" ]] || { echo "NDK r28c missing" >&2; exit 2; }
grep -q '^Pkg.Revision = 28.2.13676358$' "$NDK_PATH/source.properties" || { echo 'Use the pinned NDK r28c toolchain' >&2; exit 2; }
DECODERS=(aac ac3 eac3 dca truehd mlp mp1 mp2 mp3 flac alac opus vorbis amrnb amrwb pcm_mulaw pcm_alaw)
COMMON=(--target-os=android --enable-cross-compile --enable-static --disable-shared --enable-pic --disable-programs --disable-doc --disable-everything --disable-avdevice --disable-avformat --disable-swscale --disable-postproc --disable-avfilter --disable-network --disable-autodetect --disable-gpl --disable-nonfree --disable-version3 --enable-swresample --disable-symver --disable-debug --disable-v4l2-m2m --disable-vulkan --disable-x86asm)
for decoder in "${DECODERS[@]}"; do COMMON+=("--enable-decoder=$decoder"); done
for ABI in armeabi-v7a arm64-v8a x86 x86_64; do
  case "$ABI" in
    armeabi-v7a) TARGET=armv7a-linux-androideabi23; ARCH=arm; CPU=armv7-a; CFLAGS='-O2 -fPIC -march=armv7-a -mfloat-abi=softfp' ;;
    arm64-v8a) TARGET=aarch64-linux-android23; ARCH=aarch64; CPU=armv8-a; CFLAGS='-O2 -fPIC' ;;
    x86) TARGET=i686-linux-android23; ARCH=x86; CPU=i686; CFLAGS='-O2 -fPIC' ;;
    x86_64) TARGET=x86_64-linux-android23; ARCH=x86_64; CPU=x86-64; CFLAGS='-O2 -fPIC' ;;
  esac
  ABI_OPTIONS=()
  if [[ "$ABI" = x86 || "$ABI" = x86_64 ]]; then ABI_OPTIONS+=(--disable-asm); fi
  OUT="$BASE/native/$ABI"
  mkdir -p "$OUT" "$BASE/aar-project/src/main/jniLibs/$ABI"
  cd "$OUT"
  ARGS=("$FFMPEG/configure" "${COMMON[@]}" "${ABI_OPTIONS[@]}" "--arch=$ARCH" "--cpu=$CPU" "--cc=$TOOLCHAIN/$TARGET-clang" "--cxx=$TOOLCHAIN/$TARGET-clang++" "--ar=$TOOLCHAIN/llvm-ar" "--nm=$TOOLCHAIN/llvm-nm" "--ranlib=$TOOLCHAIN/llvm-ranlib" "--strip=$TOOLCHAIN/llvm-strip" "--extra-cflags=$CFLAGS" '--extra-ldflags=-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384')
  printf '%q ' "${ARGS[@]}" > configure-command.sh
  printf '\n' >> configure-command.sh
  echo "Configuring $ABI"
  "${ARGS[@]}" > configure.stdout.log 2>&1
  for FLAG in CONFIG_GPL CONFIG_NONFREE CONFIG_VERSION3; do
    grep -q "#define $FLAG 0" config.h || { echo "Invalid licence configuration: $FLAG" >&2; exit 3; }
  done
  grep -q '#define FFMPEG_LICENSE "LGPL version 2.1 or later"' config.h || { echo 'Unexpected FFmpeg licence' >&2; exit 4; }
  echo "Building FFmpeg $ABI"
  make -j"$JOBS" > build.log 2>&1
  LINK=("$TOOLCHAIN/$TARGET-clang++" -std=c++11 -O2 -fPIC -fvisibility=hidden -fvisibility-inlines-hidden -I"$OUT" -I"$FFMPEG" -c "$MEDIA3/libraries/decoder_ffmpeg/src/main/jni/ffmpeg_jni.cc" -o ffmpeg_jni.o)
  printf '%q ' "${LINK[@]}" > jni-compile-command.sh; printf '\n' >> jni-compile-command.sh
  "${LINK[@]}" > jni-compile.log 2>&1
  LINK=("$TOOLCHAIN/$TARGET-clang++" -nostdlib++ -shared -Wl,-soname,libffmpegJNI.so -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 -Wl,-z,relro,-z,now -Wl,--exclude-libs,ALL -Wl,--undefined=avcodec_license -Wl,--undefined=avcodec_configuration -Wl,--no-undefined -Wl,-Bsymbolic ffmpeg_jni.o -Wl,--start-group libswresample/libswresample.a libavcodec/libavcodec.a libavutil/libavutil.a -Wl,--end-group -landroid -llog -lm -lz -o libffmpegJNI.unstripped.so)
  printf '%q ' "${LINK[@]}" > jni-link-command.sh; printf '\n' >> jni-link-command.sh
  "${LINK[@]}" > jni-link.log 2>&1
  "$TOOLCHAIN/llvm-strip" --strip-debug -o "$BASE/aar-project/src/main/jniLibs/$ABI/libffmpegJNI.so" libffmpegJNI.unstripped.so
  "$TOOLCHAIN/llvm-readelf" -lW "$BASE/aar-project/src/main/jniLibs/$ABI/libffmpegJNI.so" > elf-program-headers.txt
  "$TOOLCHAIN/llvm-readelf" -dW "$BASE/aar-project/src/main/jniLibs/$ABI/libffmpegJNI.so" > elf-dynamic.txt
  echo "Completed $ABI"
done
