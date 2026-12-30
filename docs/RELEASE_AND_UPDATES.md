# NEXVR Release, Signing & In-App Update Architecture

## 1. Central API Configuration

All GitHub and update endpoints are isolated in [`ApiConfig.kt`](../app/src/main/java/com/nexvr/app/config/ApiConfig.kt):

- `API_BASE_URL` = `https://api.github.com/repos/abuhossain11/NEXVR`
- `UPDATE_API_URL` = `https://api.github.com/repos/abuhossain11/NEXVR/releases/latest`
- `GITHUB_REPOSITORY_URL` = `https://github.com/abuhossain11/NEXVR`
- `RELEASES_API_URL` = `https://api.github.com/repos/abuhossain11/NEXVR/releases`

---

## 2. How the One-Time Install & Update Flow Works

1. **Throttled Launch Check + Manual Check**:
   - On startup, `MixedRealityViewModel` checks whether `AUTO_CHECK_INTERVAL_MS` (6 hours) has elapsed since `lastUpdateCheckMs` before calling `ApiConfig.UPDATE_API_URL`.
   - Users can also trigger **Check Now** inside the **Updates** window (`VirtualAppType.UPDATES`) at any time.
2. **Semantic Version Comparison**:
   - `VersionComparator.isRemoteNewer(BuildConfig.VERSION_NAME, release.tagName)` compares `major.minor.patch`.
3. **Update Banner & In-App Screen**:
   - When an update is available, an **Update Available** chip appears on the top bar and leads directly to the **Updates** window showing installed version, latest version, changelog, download progress, and install instructions.
4. **Download & SHA-256 Verification**:
   - `NexVrUpdateManager.downloadAndVerifyUpdate()` streams the `.apk` asset into app-scoped storage (`Download/updates/`) while computing a live `SHA-256` digest.
   - If the GitHub Release includes a `.sha256` asset, asset `digest`, or `SHA-256:` line in the release notes, NEXVR verifies an exact match before allowing installation and deletes any mismatched file.
5. **Android-Supported APK Installation**:
   - Android does not permit third-party apps without privileged system permissions to silently overwrite themselves.
   - NEXVR checks `packageManager.canRequestPackageInstalls()`, guides the user to `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` if needed, and launches `Intent.ACTION_VIEW` via `androidx.core.content.FileProvider` (`application/vnd.android.package-archive`).

---

## 3. Signing Certificate Continuity (Critical for Preserving Data)

Android only allows upgrading an existing installation without uninstalling (preserving `DataStore` settings, notes, scripts, and high scores) if **every release APK is signed with the exact same signing key**.

### Configuring GitHub Actions Release Signing Secrets

1. Generate a persistent release keystore locally (never commit this `.jks` file or its passwords):
   ```bash
   keytool -genkey -v -keystore nexvr-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias nexvr
   ```
2. Base64-encode the keystore and add these four repository secrets in **GitHub → Settings → Secrets and variables → Actions**:
   - `NEXVR_KEYSTORE_BASE64`
   - `NEXVR_STORE_PASSWORD`
   - `NEXVR_KEY_ALIAS`
   - `NEXVR_KEY_PASSWORD`
3. Tag a release (`git tag v3.3.0 && git push origin v3.3.0`) to trigger [`.github/workflows/release.yml`](../.github/workflows/release.yml), which builds the APK, generates its `.sha256` checksum, and publishes the GitHub Release automatically.

> **Google Play Alternative**: If NEXVR is later published on Google Play, Google's official `com.google.android.play:app-update-ktx` (`AppUpdateManager`) can be integrated alongside this GitHub Releases updater for Play Store-managed flexible/immediate updates.
