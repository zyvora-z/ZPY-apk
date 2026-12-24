# ZPY — Python IDE for Android

ZPY is an Android Python workspace built with Kotlin and an embedded CPython runtime powered by Chaquopy.

## Included in this build
- Native Kotlin editor interface
- Execute Python source in the embedded CPython 3.11 runtime
- Open and save Python/text files using Android's document picker
- Persistent last-edited source
- Integrated command terminal: `python`, `python -c`, `pip`, `ls`, `pwd`, `cd`, `cat`, `mkdir`, `touch`, `echo`, `help`
- Runtime info and package listing
- PyPI installer for universal `py3-none-any` / `none-any` wheels, including dependency attempts
- Package uninstall and show

## Package installation compatibility
The integrated installer downloads from PyPI and installs universal pure-Python wheels into ZPY's private app storage. It cannot install native binary wheels or compile C/C++ extensions. Packages requiring native Android binaries are not supported by this installer. This is a platform/runtime limitation, not a simulated success message.

## Build
Push to `main` or run **Build ZPY APK** in GitHub Actions. The APK is uploaded as the `ZPY-debug-apk` workflow artifact.

## Runtime
- Kotlin Android UI
- CPython 3.11 embedded by Chaquopy
- Android API 24+
