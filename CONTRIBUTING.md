# Contributing to Sudoku

Follow these steps to set up your build environment and compile the APK locally.

## Requirements

- Android SDK Platform 36 (`minSdk` 24, `targetSdk` 36)
- Java 11 or newer (Android Studio JBR or JDK 21)
- Gradle 9.6.0 (use the included Gradle wrapper)

## Build a Debug APK

1. Create `local.properties` in the project root with your Android SDK path:
   ```properties
   sdk.dir=C\:\\Users\\<your-user>\\AppData\\Local\\Android\\Sdk
   ```
2. If `debug.keystore` does not exist in the project root, create one:
   ```powershell
   keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   ```
3. Run the debug build:
   ```powershell
   ./gradlew assembleDebug --no-daemon
   ```
4. Find the output APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Build a Signed Release APK

1. If you do not have a release keystore, create `my-upload-key.jks` with alias `upload`:
   ```powershell
   keytool -genkeypair -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Set your signing environment variables in PowerShell:
   ```powershell
   $env:STORE_PASSWORD = 'your_keystore_password'
   $env:KEY_PASSWORD = 'your_key_password'
   ```
3. If your keystore is outside the project folder, set `KEYSTORE_PATH`:
   ```powershell
   $env:KEYSTORE_PATH = 'C:\path\to\my-upload-key.jks'
   ```
4. Run `assembleRelease` for an APK or `bundleRelease` for an Android App Bundle:
   ```powershell
   ./gradlew assembleRelease --no-daemon
   ```
5. Find the signed APK at `app/build/outputs/apk/release/app-release.apk`.

> [!IMPORTANT]
> Never commit `my-upload-key.jks`, `debug.keystore`, `.env`, or `local.properties`. The `.gitignore` file lists all four files.
