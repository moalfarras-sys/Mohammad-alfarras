# MoPlayer Pro Play LibVLC dependency

The Play flavor uses `app/libs/libvlc-moplayer-lgpl-3.7.6.aar` instead of the
upstream Maven AAR. The upstream 3.7.6 native binary contains GPL modules,
including DVD support; its LGPL Maven metadata alone does not describe those
components. The sideload flavor still uses that upstream binary and retains its
independent GPL/source-distribution obligations. This change does not relicense
MoPlayer or qualify any unrelated release.

This native build uses upstream licence mode `a` (LGPL 2.1 plus permitted
advertising-clause contributions), **and** the attached module-exclusion patch.
Licence mode alone did not remove all GPL VLC modules. Fifteen module families
are omitted, including three that included GPL headers despite LGPL module
metadata. DVD reading, Live555 and legacy Real RTSP support are not included.
HTTP/HTTPS, HLS, MPEG-TS, FFmpeg decoding and the application's fallback path
remain. Do not promise every legacy protocol, codec or physical TV is supported.

`sources.json` pins the JNI commit, VLC base, patched source tree, contrib archives
and packaged native hashes. `verification.json` records all four actual builds:
252–257 linked modules, 699–715 audited source/header dependencies per ABI, no
linked GPL module metadata or identified GPL source dependencies, and FFmpeg's
GPL/nonfree/version3 flags all zero. These checks describe the selected build;
they are not a whole-app legal opinion. Full contribution and NDK notices are
included in the AAR and source bundle.

The Java wrapper, manifest and layout resources are unchanged upstream 3.7.6
files. Only revision strings identify this native configuration. No GPL Lua
scripts are packaged. The unused upstream HRTF data asset is omitted.

## Corresponding source and rebuilding

Public dependency distribution (AAR, exact source bundle and hashes):
https://github.com/moalfarras-sys/Mohammad-alfarras/releases/tag/moplayer-libvlc-lgpl-3.7.6

Published and fetched without authentication on 13 November 2026; exact bytes
matched local hashes:

- AAR: 79,306,407 bytes, SHA-256
  `b3a3c97480dd68291503be31298687a02a2bd8b1527d838970431eb6db340b1f`.
- Source archive: 535,624,103 bytes, SHA-256
  `738a43d47dcc69aaf64a8a6b8a1775f947a6c1d29d2961c3967ffdfee66745c7`.

The integrated Play APK passed eleven direct native decoding/HTTP/HLS cases on
API36 x86_64 phone and TV. Final Play release libraries matched every audited AAR
native hash. These emulator checks do not qualify every physical decoder/device.

The source bundle contains the exact JNI and patched VLC tracked trees, minimal
Git metadata for their revision/build checks, all downloaded contrib and build-tool
source archives, upstream patches, this build recipe, notices, configuration
evidence and the original Java wrapper source under `libvlcjni/libvlc/src`.
No MoPlayer credentials, signing keys or provider data belong in it.

Use Linux with Git, Python 3, a C/C++ compiler, make, cmake, autoconf/automake,
libtool, pkg-config, gettext/autopoint, flex, bison, patch, nasm, yasm, texinfo,
curl/wget, tar, xz, bzip2, gzip and unzip. The recorded build used Fedora's
`moos-dev` toolbox. SDK/NDK licences must already have been handled by the user;
the recipe does not accept agreements or install packages.

```sh
export ANDROID_SDK=/absolute/path/to/android-sdk
export NDK_64=/absolute/path/to/android-ndk-r28c
export NDK_32=/absolute/path/to/android-ndk-r21e
bash recipe/build.sh /absolute/extracted-source-bundle /absolute/new-build-directory
```

Run from the extracted bundle. All build paths must be absolute and contain no
spaces. An optional third argument selects one ABI for development. Do not build
ABIs concurrently in the same source directory. r28c is `28.2.13676358`; r21e is
`21.4.7075529`, required by the upstream 32-bit build. 64-bit ELF LOAD alignment
is 16KB; the legacy 32-bit runtime is 4KB. Archive metadata/build paths can differ
on rebuild; repeat native checks and device tests before replacing the dependency.
The full four-ABI native build was run from source. The portable recipe's source
preparation and repackaging are additionally checked against that completed build.

The libraries are dynamically linked. Recipients may modify/rebuild and replace
them, including for debugging those modifications, under the relevant LGPL
terms. Replace the AAR in an Android project and rebuild. For an existing APK,
replace the matching `lib/<ABI>/` libraries, re-align with Android build-tools
`zipalign -P 16`, and sign with your own key using `apksigner`; Android requires
uninstalling a differently signed installed app first. Preserve local data before
doing so. Google Play's official signature is not provided or required for a
separately signed rebuild. No EULA may remove the library modification/debugging
rights. `licenses/COPYING.LIB.txt` contains the full LGPL terms.

Official sources: [VideoLAN JNI](https://code.videolan.org/videolan/libvlcjni),
[VLC](https://code.videolan.org/videolan/vlc),
[Android 16KB guidance](https://developer.android.com/guide/practices/page-sizes).
