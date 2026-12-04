# Pro FFmpeg audio dependency

This replaces `org.jellyfin.media3:media3-ffmpeg-decoder:1.9.0+1`, whose published
AAR declares GPL-3.0. It retains the existing Media3 audio-extension path and
LibVLC fallback. It does not change the app's identity, screens or overall licence.

## Vendored artifact

`../../app/libs/media3-ffmpeg-lgpl-1.11.1-6.1.6.aar`

- Size: **3,701,102 bytes**.
- SHA-256: `934475e50c620992f70e4fa78bc459d39544fccc8308a225d7c3a79c3bf9c2cb`.
- AndroidX wrapper: tag `1.11.1`, commit
  `8c6678b657ede1e7883fc164ef73ed483c7796c3`, Apache-2.0, plus the explicit
  `truehd-layout.patch` JNI correction described below.
- FFmpeg: tag `n6.1.6`, commit
  `f1e3a2bf7a2f2cde936d1ed97f09a26853d20125`, unchanged source. The selected
  build is LGPL-2.1-or-later: `CONFIG_GPL`, `CONFIG_NONFREE` and `CONFIG_VERSION3`
  are all zero and the native licence string is checked. The source repository
  also contains optional GPL code that is excluded from this binary build.
- NDK: Google r28c, `28.2.13676358`. Download and installed compiler verification
  are recorded in `sources.json`. JDK 17, SDK 36, AGP 8.13.2, Gradle 8.13.
- Four ABIs: ARM32, ARM64, x86 and x86_64; every native LOAD segment is aligned to
  16KB. JNI needs only Android system libraries, with no new C++ runtime dependency.
- Audio: AAC, AC3, EAC3, DTS/DCA, TrueHD, MLP, MPEG audio, FLAC, ALAC, Opus,
  Vorbis, AMR-NB/WB and G.711. Video, encoders, network, GPL, nonfree and version3
  components are disabled. A supported-format query is not a decoding test.

The direct AAR has no Maven transitive metadata. The app explicitly declares
`androidx.media3:media3-decoder:1.11.1` alongside its other matching Media3 modules.
Consumer ProGuard rules and full Apache/LGPL texts are included in the AAR.

## Rebuild

`build.sh` is the repeatable build recipe. Use a disposable absolute directory
without spaces; FFmpeg configure rejects paths with spaces. Set `ANDROID_HOME`,
`JAVA_HOME` (JDK 17), and optionally `NDK_PATH` if r28c is outside the SDK. On Linux,
install standard native build tools (`make`, a host C compiler, shell and Git).
The script does not install tools or accept any licence agreement.

```sh
export ANDROID_HOME=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk-17
export NDK_PATH=/path/to/android-ndk-r28c
bash apps/moplayer-pro-android/third_party/ffmpeg/build.sh /absolute/path/ffmpeg-build
```

It fetches only the two pinned official source tags and verifies exact commit IDs
and unmodified tracked sources, then applies the included JNI patch before compiling. To use the accompanying source
archive without fetching either source repository:

```sh
bash apps/moplayer-pro-android/third_party/ffmpeg/build.sh /absolute/path/ffmpeg-build /path/to/extracted-source-bundle
```

The archive's file checksums are verified first. SDK, NDK and Java/Maven/Gradle
toolchains/dependencies must already be available; offline source reuse is not a
promise that all build dependencies have been downloaded. Rebuilds may differ in
archive metadata or build paths; compare extracted code/configuration and repeat
native/device checks before replacing the vendored dependency.

FFmpeg source is unchanged. The Apache AndroidX JNI wrapper includes a focused
TrueHD correction: initialize its channel layout from the actual input format and
preserve that layout across decoder flushes. This addresses reproduced silent
stereo TrueHD playback and the reset path described in
[upstream issue 1843](https://github.com/androidx/media/issues/1843). The patch is
included with the exact modified source and must be validated using stereo,
surround and seek fixtures. x86 assembly is disabled because
the exact FFmpeg/Clang combination did not compile its inline assembly. ARM audio
optimizations are retained. JNI uses `-nostdlib++`, checks undefined symbols and
sets explicit 16KB ELF linker alignment. The app preserves its defensive native
loader and fallback behavior.

## Source and relinking distribution

Prepared local source/relink bundle:
`artifacts/google-play/lgpl-decoder/distribution/moplayer-ffmpeg-lgpl-1.11.1-6.1.6-source-relink.tar.gz`.

The bundle contains the exact FFmpeg source tree and relevant AndroidX wrapper
source, full licence texts, build and relink scripts, per-ABI configure/link
commands, static FFmpeg libraries, the Apache JNI object and unstripped JNI
library. `relink.sh` lets recipients relink the wrapper after changing/rebuilding
FFmpeg. The application notices preserve applicable modification and debugging
rights; do not add an EULA clause that removes them.

The verified public distribution location is:
https://github.com/moalfarras-sys/Mohammad-alfarras/releases/tag/moplayer-ffmpeg-lgpl-1.11.1-6.1.6

The AAR and exact source/relink archive were published together as a dedicated
GitHub prerelease on 12 November 2026; asset digests match local bytes. Archive
SHA-256: `3aa6a96b260a8f61e464965b3f5d38262e5600d7069a57c250ba1f53f6a05a0d`.
Ten forced audio-decoding cases passed on API36 x86_64 phone and TV, including
stereo/surround TrueHD and seeking. The final Play AAB checks passed; Google Play
upload/review remains a separate gate. This dependency release is not an app
publication. LibVLC retains its separate source/licence obligations; this dossier
covers the replacement audio dependency.

Primary sources checked 12 November 2026:

- [Official AndroidX FFmpeg module](https://github.com/androidx/media/blob/1.11.1/libraries/decoder_ffmpeg/README.md).
- [FFmpeg licence and compliance guidance](https://ffmpeg.org/legal.html).
- [Android 16KB guidance](https://developer.android.com/guide/practices/page-sizes).
- [Android AAR dependency guidance](https://developer.android.com/studio/projects/android-library).

The upstream README recommends the older 6.0 FFmpeg branch. This build instead
pins maintained 6.1.6 with the same libavcodec major (60); the exact JNI combination
requires the accompanying synthetic-device decoding tests. Static checks alone do
not certify every physical TV's codecs, every media file or the whole application.
