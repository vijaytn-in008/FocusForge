# Issue Log: Android 12 Install Hang & Release Keystore Mismatch

**Date:** 2026-12-03  
**Branch:** `phase4` (`v1.1.1`, `versionCode = 3`)  
**Severity:** High (Blocked installation on Samsung Android 12 devices; forced one-time uninstall for keystore switch)

---

## 1. What Happened

1. **Android 12 (`PackageInstaller`) Hang at ~25%:**
   - Release APKs (`app-standard-release.apk`) hung indefinitely during installation on Samsung Android 12 (both from WhatsApp and File Manager).
   - **Root causes:**
     - `app/build.gradle.kts` fell back to `~/.android/debug.keystore` (`CN=Android Debug`) when `FOCUSFORGE_KEYSTORE_PATH` was unset, while `isDebuggable = false`. Play Protect / Samsung App Security stalls on debug-signed release APKs.
     - `isMinifyEnabled = false` left **45 MB of unminified DEX** (including thousands of unused `material-icons-extended` classes), slowing down `dex2oat` verification and security scanning.
     - `DnsVpnService` in `AndroidManifest.xml` had `android:exported="false"` alongside an `android.net.VpnService` `<intent-filter>` (fixed to `android:exported="true"` with `BIND_VPN_SERVICE`).

2. **Keystore Mismatch on Upgrade:**
   - Switching from `debug.keystore` to a proper release keystore (`.local/koorvaal-release.jks`, `CN=KoorVaal`) fixed the Android 12 hang and shrank the APK from **15 MB -> 5.0 MB** (with R8 enabled).
   - However, Android rejects in-place upgrades when the signing certificate changes, meaning devices with an older `debug.keystore` build must **uninstall once** (clearing local app data) before installing the release-signed APK.

---

## 2. How to Prevent This Forever

1. **Single Persistent Release Keystore (Never Use `debug.keystore` for Release)**
   - Every `release` build MUST be signed with `.local/koorvaal-release.jks` (or CI secret `FOCUSFORGE_KEYSTORE_PATH`).
   - **Never change or delete `.local/koorvaal-release.jks`.** Back up `.local/koorvaal-release.jks`, its alias (`koorvaal`), and passwords in a secure password manager / encrypted backup outside the repo.

2. **Always Keep R8 Shrinking Enabled in `release`**
   - Keep `isMinifyEnabled = true` and `isShrinkResources = true` in `app/build.gradle.kts` (`release` block) and verify `app/proguard-rules.pro` after adding new Room/Hilt/reflection libraries.

3. **Pre-Share APK Verification Gate**
   Before sending any APK to testers or users, verify:
   ```bash
   # 1. Confirm APK is signed with CN=KoorVaal (NEVER CN=Android Debug) and v2+v3 pass:
   /home/vijay/Android/Sdk/build-tools/*/apksigner verify --verbose --print-certs app/build/outputs/apk/standard/release/app-standard-release.apk

   # 2. Confirm APK size is compact (~5 MB, not 15+ MB unminified):
   ls -lh app/build/outputs/apk/standard/release/app-standard-release.apk
   ```
   - Always increment `versionCode` in `app/build.gradle.kts` for every shared release.

4. **Phase 5 Safeguard: Local Data Export / Import**
   - Add a **Backup & Restore (JSON export/import)** feature in Phase 5 for Time Blocks, Tasks, Activities, Sessions, and Streak data so users never lose data if they reinstall or switch devices.
