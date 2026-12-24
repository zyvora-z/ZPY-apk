# ZPY — Python IDE for Android

ZPY is a native Android Python workspace built with Kotlin and embedded CPython 3.11 through Chaquopy.

## Current features
- Embedded CPython execution for editor code and Python files.
- Project workspace stored persistently in app-private storage.
- Create, browse, open, edit and save project files.
- Import and export text/Python files through Android's document picker.
- Integrated terminal with Python execution, working-directory navigation, listing, reading and creating workspace files.
- PyPI package manager: install, list, show and uninstall.
- Persistent editor draft and selected file.
- Adjustable editor font size.
- Custom ZPY launcher icon.
- Runtime information.

## Python package compatibility
The package installer downloads and installs universal `py3-none-any` wheels from PyPI into the app's private site-packages directory. Packages which require native C/C++ extensions, platform-specific binary wheels, system libraries, or compilation are not supported by this installer. This is a genuine Android ABI/runtime constraint; it is not reported as a successful install.

## Build
GitHub Actions builds a debug APK on every push to `main`. Open the latest successful **Build ZPY APK** run and download the `ZPY-debug-apk` artifact.

## Technical stack
- Kotlin / Android SDK 35
- CPython 3.11 embedded by Chaquopy
- Minimum Android API 24
