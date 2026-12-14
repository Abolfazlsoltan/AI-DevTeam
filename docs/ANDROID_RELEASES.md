# Android release signing and in-app updates

AI DevTeam uses one permanent Android release identity. The private JKS keystore is never committed to this repository. GitHub Actions receives it only through the repository Actions secret:

- `AI_DEVTEAM_SIGNING_BUNDLE_BASE64`: Base64-encoded ZIP containing `ai-devteam-release.jks` and `signing.json`.

## One-time repository setup

1. Keep the separately supplied `AI-DevTeam-signing-backup.zip` in a private, backed-up location. It contains the private release key and signing credentials. Never upload it to the repository, a public issue, or a chat.
2. Open **Settings → Secrets and variables → Actions** in the AI-DevTeam GitHub repository.
3. Choose **New repository secret**.
4. Name it exactly `AI_DEVTEAM_SIGNING_BUNDLE_BASE64`.
5. Paste the complete contents of the separately supplied `AI-DevTeam-signing-secret.txt` file as the secret value and save it.
6. Open **Actions → Android CI and Signed Releases**, choose the `main` branch, and run the workflow once. A successful run publishes a signed APK and update manifest as a GitHub Release.

The secret value is only read by the release workflow. Pull-request builds do not receive it. The workflow masks signing passwords and never writes signing material into the repository.

## Release and update behavior

- Main-branch pushes and manual runs produce a signed GitHub Release after the permanent signing secret is configured.
- Each release receives a monotonically increasing Android `versionCode`, a version name, an APK and a JSON manifest containing the APK SHA-256 digest.
- The app checks the latest GitHub Release on startup. A manual check and install control is also available under **Settings → App update**.
- Before download, the app validates the application ID, release version and manifest. After download it verifies SHA-256, APK package/version metadata and that the signing certificate matches the installed app.
- Android's own package installer performs the in-place update. It replaces the app package without uninstalling it, so app-private workspace data, settings and local model files remain in place.
- Android requires the user to approve the install. On the first update, Android may also ask to allow **Install unknown apps** for AI DevTeam. This permission is used only to hand the verified APK to Android's installer; it does not grant silent installation.

## Important signing continuity

The release keystore is the app's permanent identity. Every future release must use this exact key and alias. Losing the backup or generating a different key will prevent Android from updating an already installed release in place. Keep at least one encrypted/offline backup. Do not rotate or regenerate the signing identity after installation.

The earlier CI-only Debug APK is signed with Android's debug certificate and is not the first install for this update channel. Install the first APK from the signed GitHub Release after the one-time secret setup. A Debug-signed install cannot be updated to this Release-signed identity without uninstalling it first.

## Local build

Debug verification remains available without signing secrets:

```bash
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

A local Release build requires the same keystore and the four environment variables used by the CI workflow. Do not put their values in Gradle files or source control.


The permanent signing secret is configured in the repository Actions settings. New main-branch commits now build and publish signed releases automatically.
