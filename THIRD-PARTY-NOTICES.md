# Third-party notices

The project’s original code is distributed under MIT. The following components keep their own terms.

- The Gradle Wrapper uses Apache License 2.0. The upstream license and notices are in [licenses](licenses/). [Upstream Gradle](https://github.com/gradle/gradle)
- AndroidX, including Media3, uses Apache License 2.0. The APK includes an explicit notice and a copy of the Apache license in its assets. [Upstream AndroidX Media](https://github.com/androidx/media)
- The Android APK includes the FreeRDP 3.33.0 Android client libraries (Apache License 2.0) and the libraries they load: OpenSSL (Apache 2.0), FFmpeg (LGPL 2.1 or later, no GPL parts), OpenH264, Opus, libjpeg-turbo, libpng, libwebp, cJSON and uriparser. They come unchanged from F-Droid's signed aFreeRDP build of FreeRDP's source. Origin, hashes, versions, source links and every license text are in [licenses/freerdp-android](licenses/freerdp-android/README.md), and the APK carries the same files in its assets.
- NAudio.Core and NAudio.WinMM 2.2.1 use the MIT License. Copyright Mark Heath and contributors. [Upstream NAudio](https://github.com/naudio/NAudio)
- Microsoft Edge WebView2 SDK 1.0.3124.44 uses Microsoft’s WebView2 SDK terms. The Windows package includes its license and notice. A separately installed WebView2 Runtime is required.
- The self-contained Windows build redistributes Microsoft .NET runtime components. The Windows package includes their license and third-party notices.
- The Windows setup package bundles Node.js v24.22.3 (`node\node.exe`, the official signed binary, checked by SHA-256 and the OpenJS Foundation signature before it is used). Node.js uses the MIT License; its full license, with the notices of the components it bundles, is in [licenses/Node.js-LICENSE.txt](licenses/Node.js-LICENSE.txt). [Upstream Node.js](https://github.com/nodejs/node)
- Tailscale is installed separately. No Tailscale binary is bundled.
