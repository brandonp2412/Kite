# Kite Android builds

Requirements: Android SDK 37, JDK 25, NDK, cargo-ndk, Android Rust targets and initialized Rust SDK submodule.

Build APKs using `./gradlew :androidApp:assembleDebug -PandroidAbi=arm64-v8a` or `./gradlew :androidApp:assembleRelease -PandroidAbi=arm64-v8a`.

All variants use `app.kite`, except the Google Play bundle. Another developer holds `app.kite` on Play, so `-PplayStore=true` switches that build to `com.presley.kite`. Never install a Play build expecting it to update an `app.kite` install. Build the bundle with:

```sh
./gradlew :androidApp:bundleRelease -PplayStore=true \
  -PandroidAbi=arm64-v8a,armeabi-v7a,x86_64 \
  -PkiteSigningProperties=$HOME/.config/android-signing/google-play.properties
```

 Local release builds use the existing Flex signing properties if available; CI uses the four `KITE_RELEASE_*` environment variables. Explicit `-PfdroidBuild=true` disables both signing sources, producing an unsigned APK for reproducible verification. Check `./gradlew :androidApp:signingReport` and the APK certificate before publishing binaries.

Existing private `app.kite.revenge.debug` data does not migrate automatically to `app.kite`. Preserve it; never uninstall either package to resolve a signature mismatch.

Installing `app.kite` does not transfer Matrix sessions from `app.kite.revenge.debug` or from the older Flutter Kite build. Users must sign in to the new client again, restore cross-signing/recovery keys as applicable, and only then remove older builds if they choose. Never upgrade across incompatible data formats by copying private Android app databases.

## Versioning

Kite Android `versionCode` is derived as `(major - 1) * 10_000 + minor * 1_000 + patch` (major 1–2100, minor 0–9, patch 0–999). Thus `1.0.94` becomes **94**, `1.0.95` becomes 95, `1.1.0` becomes 1000, and `2.0.0` becomes 10000. The reserved `1.0.0` tuple yields zero and is not buildable under this pre-store scheme. CI runs `verifyKiteVersionCodes` to guard the mapping.

Local builds default to the current development version (1.0.117). Override with `-PandroidVersionName` for a subsequent version. GitHub Actions passes the release tag. Use `./gradlew :androidApp:printKiteAndroidVersion` to confirm the exact code before building.

**Compatibility:** Older private and GitHub APKs used much higher codes (including `101000094` and `100094`). Android cannot update those installations in place to code 94. An explicitly authorised clean reinstall erases local sessions/settings; recover Matrix accounts and encryption using verified credentials and recovery keys. Do not uninstall without the user's specific approval and a recovery plan.

## Tagged GitHub releases

Commit `release-notes/<version>.txt` and run `.github/workflows/release.yml` by hand. It compiles the Matrix SDK (`native.yml`, cached per SDK commit so it is skipped when the SDK has not changed), runs the checks, tags the version, packages separately for `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`, checks APK signatures and bundled native ABI libraries, publishes signed APKs plus SHA-256 checksums to the matching GitHub Release, and then sends a `com.presley.kite` bundle to Google Play production with fastlane. The Play listing is in `fastlane/metadata/play`; it shares everything except the title with F-Droid. Version names match tags; Android version codes increase with semantic versions.

Configure GitHub Actions repository secrets `KITE_RELEASE_KEYSTORE_BASE64` (base64-encoded JKS), `KITE_RELEASE_STORE_PASSWORD`, `KITE_RELEASE_KEY_ALIAS`, `KITE_RELEASE_KEY_PASSWORD`, and `GOOGLE_PLAY_JSON_KEY` (the Play service account JSON) before pushing future tags. Use the same signing certificate as earlier `app.kite` builds or Android will reject updates. Never commit a keystore or passwords.


### Local signed Android builds

The local release build reuses Flex’s existing Android signing properties at `~/.config/android-signing/flexify-release.properties`. Run `./gradlew :androidApp:assembleRelease -PandroidAbi=arm64-v8a`. An alternate properties file may be selected using `-PkiteSigningProperties=/path/to/file.properties`. Keep signing material outside the repository. CI uses the four KITE_RELEASE_* environment variables; F-Droid remains unsigned.
