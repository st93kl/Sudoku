# Release Process

This project uses Semantic Versioning (`MAJOR.MINOR.PATCH`, for example `2.4.1`). The workflow in [.github/workflows/release.yml](.github/workflows/release.yml) runs when you push a Git tag in `vMAJOR.MINOR.PATCH` format.

## Prepare a Release

1. Update `versionCode` and `versionName` (`MAJOR.MINOR.PATCH`) in [app/build.gradle.kts](app/build.gradle.kts).
2. Update **Latest Release** in [README.md](README.md).
3. Regenerate the store screenshots:
   ```powershell
   ./gradlew testDebugUnitTest --tests "com.example.ScreenshotGeneratorTest"
   ```
4. Match each Git tag (for example, `v2.4.1`) to `versionName` in [app/build.gradle.kts](app/build.gradle.kts).

## Repository Secrets

Before you trigger a release, add these secrets to your GitHub repository:

- `KEYSTORE_BASE64`: Base64-encoded contents of `my-upload-key.jks`
- `STORE_PASSWORD`: Password for the release keystore
- `KEY_PASSWORD`: Password for the `upload` key alias

## Automated Workflow Steps

When you push a `v*` tag, GitHub Actions runs these steps:

1. Check out the repository and set up JDK 21 and Gradle.
2. Run the unit tests with `./gradlew testDebugUnitTest --no-daemon`.
3. Decode the `KEYSTORE_BASE64` secret into `my-upload-key.jks`.
4. Build the signed release APK with `./gradlew assembleRelease --no-daemon`.
5. Delete the temporary keystore file after the build finishes.
6. Publish a GitHub Release with `app/build/outputs/apk/release/app-release.apk` and generated release notes.
