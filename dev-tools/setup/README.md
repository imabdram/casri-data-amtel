# Development setup

Install Java 17+, Android SDK/platform-tools, and Git. Ensure `java`, `adb`, and `git` are available on PATH, or set `JAVA_HOME` and `ANDROID_HOME`/`ANDROID_SDK_ROOT`. Enable USB debugging on a dedicated test phone and authorize the computer.

The project uses `gradlew.bat`; no global Gradle installation is required. If the wrapper cannot download Gradle 8.7, use the local Gradle installation documented in the root `README.md`. Never place keystores or other secrets in this toolkit.
