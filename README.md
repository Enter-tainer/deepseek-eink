# DeepSeek E-Ink

An LSPosed module using libxposed API 102 for `com.deepseek.chat`, currently
matched to DeepSeek 2.2.2 (version code 233).

Features:

- Quantizes app UI paint to black and white.
- Draws large filled UI shapes as white surfaces with black borders.
- Leaves bitmap content unchanged.
- Turns DeepSeek's streaming auto-follow into one half-screen jump at a time.
- Maps volume down/up to page down/up.

Build with Gradle 8.9 and Android SDK 35:

```powershell
gradle.bat :app:assembleDebug --offline
```

Install the APK, enable the module for DeepSeek in LSPosed, then force-stop and
restart DeepSeek. The stream hook uses the obfuscated 2.2.2 class signatures;
the monochrome and volume-key hooks are generic.
