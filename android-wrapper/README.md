# Local PDF Tools for Android

The original web application (root `index.html`) is unchanged and remains authoritative.

This lightweight Android WebView application packages the **feature/optimized-pdf-splitting** web source with the pinned PDF-lib and Ghostscript WASM dependencies. No Android Studio is required to build: GitHub Actions compiles the APK.

The build step `python3 android-wrapper/prepare-assets.py` produces assets from the branch's original web sources and downloads the pinned libraries before compiling. The assets are never fetched on the Android device.

Android's system file chooser opens PDF/image files. Save links invoke the system Create Document picker. The wrapper uses a local HTTPS asset URL and has no INTERNET permission. No network access or backend PDF upload is required.

Build through GitHub Actions. Download `Local-PDF-Tools-APK` from a successful run and extract `app-debug.apk`.

**Validation required:** Android install, offline startup, merge, standard split, optimized split, combined split, compression presets, images-to-PDF, and saving documents. Debug APK is for testing only.

**Limitations:** Performance and memory limits of WebView and Ghostscript WASM still apply; saving currently buffers the completed PDF in memory. Confirm large-file behavior on an actual Android device before production release.
