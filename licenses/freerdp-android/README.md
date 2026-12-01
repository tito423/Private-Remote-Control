# FreeRDP native libraries in the Android app

The Android app's optional **Windows sign-in** (RDP) uses the FreeRDP 3.33.0 Android client libraries. They are not built in this repository: `android/build.ps1 -RdpArchive` copies the `lib/*/*.so` files out of the aFreeRDP APKs that F-Droid builds from FreeRDP's public source.

| ABI | F-Droid APK | SHA-256 |
|---|---|---|
| arm64-v8a | [com.freerdp.afreerdp_3330003.apk](https://f-droid.org/repo/com.freerdp.afreerdp_3330003.apk) | `8dead9aea60714348db7ed50412b90a06a755d615f77d9429bf180d71bc68b89` |
| x86_64 | [com.freerdp.afreerdp_3330009.apk](https://f-droid.org/repo/com.freerdp.afreerdp_3330009.apk) | `294cd8301232f554ccff02c76d28b7b492d8f07e146d62e9b61695ffbcf70233` |

- Built by F-Droid from FreeRDP commit [`5a10d7b`](https://github.com/FreeRDP/FreeRDP/commit/5a10d7b6b79a2fbc62e8eba77085cd356dc303a6) (tag 3.33.0) with NDK 29.0.13113456. Build recipe: [fdroiddata metadata](https://gitlab.com/fdroid/fdroiddata/-/blob/master/metadata/com.freerdp.afreerdp.yml).
- Complete corresponding source: [arm64-v8a source tarball](https://f-droid.org/repo/com.freerdp.afreerdp_3330003_src.tar.gz), [x86_64 source tarball](https://f-droid.org/repo/com.freerdp.afreerdp_3330009_src.tar.gz), and [FreeRDP on GitHub](https://github.com/FreeRDP/FreeRDP).
- Both APKs are signed by F-Droid (certificate SHA-256 `b10856928c4cef2aa6c81115fdce8e47492139ba1a573b50293731177cec9eda`) and match the hashes in F-Droid's `index-v2.json`. The build script runs `apksigner verify` on each one before copying anything.
- `libsqlcipher.so` is left out: it is aFreeRDP's own bookmark database, and this app does not load it.

## Components and licenses

| Library files | Component | License | Text |
|---|---|---|---|
| `libfreerdp3`, `libfreerdp-client3`, `libfreerdp-android`, `libwinpr3` | FreeRDP 3.33.0 | Apache License 2.0 | [FreeRDP-LICENSE.txt](FreeRDP-LICENSE.txt) |
| `libcrypto`, `libssl`, `legacy` | OpenSSL 4.0.1 | Apache License 2.0 | [OpenSSL-LICENSE.txt](OpenSSL-LICENSE.txt) |
| `libavcodec`, `libavformat`, `libavfilter`, `libavdevice`, `libavutil`, `libswresample`, `libswscale` | FFmpeg 7.1.4, built without `--enable-gpl` or non-free parts | GNU LGPL 2.1 or later | [FFmpeg-COPYING.LGPLv2.1.txt](FFmpeg-COPYING.LGPLv2.1.txt) |
| `libopenh264` | Cisco OpenH264 | BSD 2-Clause | [openh264-LICENSE.txt](openh264-LICENSE.txt) |
| `libopus` | Opus 1.5.2 | BSD 3-Clause | [opus-COPYING.txt](opus-COPYING.txt) |
| `libjpeg` | libjpeg-turbo 3.1.4.1 | IJG + BSD 3-Clause + zlib | [libjpeg-turbo-LICENSE.md](libjpeg-turbo-LICENSE.md) |
| `libpng`, `libpng16` | libpng 1.6.58 | PNG Reference Library License v2 | [libpng-LICENSE.txt](libpng-LICENSE.txt) |
| `libwebp`, `libwebpdecoder`, `libwebpdemux`, `libwebpmux`, `libsharpyuv` | libwebp | BSD 3-Clause + patent grant | [libwebp-COPYING.txt](libwebp-COPYING.txt), [libwebp-PATENTS.txt](libwebp-PATENTS.txt) |
| `libcjson` | cJSON | MIT | [cJSON-LICENSE.txt](cJSON-LICENSE.txt) |
| `liburiparser` | uriparser | BSD 3-Clause | [uriparser-COPYING.txt](uriparser-COPYING.txt) |

The LGPL libraries are separate shared objects (`.so`) loaded at run time, so you can replace them with your own builds from the source above.
