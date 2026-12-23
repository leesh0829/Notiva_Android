# Android icons and updates

Version 0.1.1, versionCode 2. The original package ID `com.novita.android` and existing signing key are retained. App startup checks the public stable release feed `leesh0829/Notiva_Android` without blocking normal use; the visible update action also supports a manual check. Downloads require a user action, then package/version, size, SHA-256 and signer checks before the normal Android installer. Cancelling settings/installation does not reopen it.

Build: Java 21, Android SDK 35. Run the existing web build/sync first for Pengxiv, then `bash gradlew testDebugUnitTest assembleRelease` in the native Android directory. `TOYPROJECT_ANDROID_KEYSTORE` selects the existing installation key. Never replace that key for an existing install.

CI secret `ANDROID_UPDATE_KEYSTORE_BASE64` stores the original key encrypted in GitHub. The workflow uploads APK + update.json artifacts. An android-v tag publishes the validated build to the public application repository.
