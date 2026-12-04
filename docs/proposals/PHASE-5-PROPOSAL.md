# Phase 5 Proposal — Tamper Resistance, Emergency Path & Security Audit

**Author:** KoorVaal (`com.koorvaal.app`)  
**Date:** 2026-12-05 (Updated after Phase 4 ship)  
**Status:** PARTIALLY SHIPPED — Encrypted Export/Import & Daily Auto-Backup shipped in Phase 4; Security Lock & Audit Log remaining  
**Room DB Version:** 6 → 7 (migration required for `security_audit_logs`)  
**New permissions:** NONE (uses existing biometric + AndroidKeyStore)

---

## 1. Scope

Harden KoorVaal against casual self-sabotage while always keeping an emergency
escape hatch.

### 1.1 Already Shipped in Phase 4 (Moved Out of Phase 5 Backlog)

- **Encrypted Export & Restore (`BackupRestoreManager.kt`):** Exports all Time Blocks, Tasks, Activities, Activity Logs, Focus Sessions, Block Runs, Custom Categories, and Profile Name into an AES-256-GCM (`KVBAK1:` / PBKDF2-HMAC-SHA256) encrypted `.kvbak` file (or plain `.json` export) in `Downloads/KoorVaal/` or via SAF, surviving uninstalls.
- **Encrypted Daily Auto-Backup:** Automatic daily `.kvbak` snapshot in `Downloads/KoorVaal/koorvaal-daily-autobackup.kvbak`, toggleable in **Profile & Backup**.

### 1.2 Remaining Phase 5 Must-Ship

| # | Feature | Layer |
|---|---------|-------|
| 5-A | **PIN / biometric lock on settings** — Require biometric or 4-6 digit PIN to open Shield settings, change profile, modify blocked apps, or access DNS Protection. Use existing `androidx.biometric` + AndroidKeyStore. | `security/AppLockManager.kt`, UI gates |
| 5-B | **Emergency path (always available)** — Even when locked, user can always: (1) do a 5-minute pause (existing), (2) hold-to-confirm 60s emergency bypass (existing in BlockedAppActivity), (3) completely disable all enforcement via a 60-second hold-to-confirm on a dedicated "Emergency OFF" button in Shield. All emergency actions are logged. | `security/EmergencyManager.kt`, UI |
| 5-C | **Uninstall friction (advisory only)** — When STRICT mode is active, show a toast/notification if the user opens App Info for KoorVaal (detected via `ACTION_APPLICATION_DETAILS_SETTINGS` broadcast or usage events). No Device Admin, no actual prevention. | `security/UninstallGuard.kt` |
| 5-D | **Change-gate configurable delay** — Upgrade RuleChangeGate so STRICT delay is configurable: 15s (default), 30s, 60s, 5min. Stored in SharedPreferences. Setting is itself behind the lock gate. | `RuleChangeGate.kt`, settings UI |
| 5-E | **Passphrase-locked `.kvbak` option (optional enhancement)** — Allow user-chosen custom passphrase on top of the existing Phase 4 AES-256-GCM `.kvbak` backup format. | `BackupRestoreManager.kt` |
| 5-F | **Emergency action audit log** — Dedicated Room table logging all emergency bypasses, emergency OFF events, and setting changes with timestamps. Viewable in a new "Security Log" sub-screen under Shield. | Room entity, UI |

### 1.2 Non-Goals

- No Device Admin API (Play Protect risk, overly aggressive for a focus app)
- No root detection or Magisk checks
- No app pinning / kiosk mode
- No remote lock/unlock
- No cloud backup (local encrypted file only)
- No scheduled auto-export (manual only in v1)
- No attempt to prevent `adb uninstall` or `pm clear`
- No encryption of the Room database at rest (would require SQLCipher, adds ~4MB)

---

## 2. Files to Add / Change

### 2.1 New Files

| File | Purpose |
|------|---------|
| `security/AppLockManager.kt` | `@Singleton`: manages lock state. Stores hashed PIN in AndroidKeyStore-encrypted SharedPreferences. Tracks `lastAuthTimeMillis` for grace period (reuses `PrivateVault.authGraceSeconds`). Exposes `isLocked: StateFlow<Boolean>`, `authenticate(activity, onSuccess, onFailure)`. |
| `security/EmergencyManager.kt` | `@Singleton`: handles "Emergency OFF" — 60s hold-to-confirm, then sets profile to OFF, disables DNS, stops services. Logs to `SecurityAuditLogEntity`. |
| `security/UninstallGuard.kt` | Advisory-only: registers usage events observer. If FocusForge's App Info is opened while STRICT, posts a sticky notification: "FocusForge is protecting your focus. Are you sure?" |
| `data/local/entity/SecurityAuditLogEntity.kt` | Room entity: id, eventType (EMERGENCY_OFF, EMERGENCY_BYPASS, SETTING_CHANGE, PROFILE_SWITCH, EXPORT, IMPORT), description, timestamp |
| `data/local/dao/SecurityAuditLogDao.kt` | Insert + query (paginated, last 100) |
| `backup/BackupExporter.kt` | Reads Room DB + SharedPreferences → serializes to JSON → encrypts with AES-256-GCM → writes via SAF |
| `backup/BackupImporter.kt` | Reads SAF file → decrypts → validates JSON schema → restores Room + prefs |
| `backup/BackupSchema.kt` | Data classes for the JSON structure inside `.ffbackup`: version, sessions, timeBlocks, blockedApps, policyPrefs, privateHashes, securityLogs |
| `backup/CryptoUtils.kt` | `deriveKey(passphrase, salt): SecretKey` using PBKDF2-HMAC-SHA256 (210,000 iterations). `encrypt(data, key): ByteArray`, `decrypt(data, key): ByteArray`. |
| `ui/security/SecurityLogScreen.kt` | Compose screen showing audit log entries |
| `ui/security/SecurityLogViewModel.kt` | HiltViewModel loading SecurityAuditLogDao |
| `ui/security/AppLockSetupDialog.kt` | Dialog for setting/changing PIN + enabling biometric |
| `ui/security/LockGateDialog.kt` | Biometric prompt or PIN entry dialog, shown before accessing gated screens |

### 2.2 Changed Files

| File | Change |
|------|--------|
| `data/local/AppDatabase.kt` | Add `SecurityAuditLogEntity`, bump to v7, add `MIGRATION_6_7`, add `securityAuditLogDao()` |
| `di/AppModule.kt` | Provide `SecurityAuditLogDao` |
| `di/RepositoryModule.kt` | Bind `AppLockManager`, `EmergencyManager` |
| `enforcement/RuleChangeGate.kt` | Make delay configurable (read from SharedPreferences: 15/30/60/300 seconds). Add `setGateDelaySeconds(seconds)`. |
| `ui/navigation/Screen.kt` | Add `SecurityLog` route |
| `ui/navigation/NavGraph.kt` | Add security log route |
| `ui/blocker/BlockedAppsScreen.kt` | Wrap content in `LockGateCheck` composable |
| `ui/protection/ProtectionScreen.kt` | Wrap content in `LockGateCheck` composable |
| `ui/home/HomeScreen.kt` | Add "Security Log" link in Shield card (when lock is enabled) |
| `BlockedAppActivity.kt` | Log emergency bypasses to SecurityAuditLogDao |
| `receiver/BootCompletedReceiver.kt` | Re-lock on boot (clear grace period) |

---

## 3. Room Schema Changes

### 3.1 New Entity: `security_audit_logs`

```sql
CREATE TABLE IF NOT EXISTS `security_audit_logs` (
    `id`          INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `eventType`   TEXT NOT NULL,    -- EMERGENCY_OFF | EMERGENCY_BYPASS | SETTING_CHANGE | PROFILE_SWITCH | EXPORT | IMPORT
    `description` TEXT NOT NULL,    -- Human-readable, never contains domain names
    `timestamp`   INTEGER NOT NULL
);
```

### 3.2 Migration 6 → 7

```kotlin
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `security_audit_logs` (
                `id`          INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `eventType`   TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `timestamp`   INTEGER NOT NULL
            )
        """.trimIndent())
    }
}
```

**Rollback safety:** Additive only. No existing data touched.

---

## 4. Architecture Notes

### 4.1 Layer Map

```
┌──────────────────────────────────────────────┐
│ UI Layer                                     │
│  LockGateDialog    ← biometric/PIN prompt    │
│  EmergencyOFFDialog ← 60s hold-to-confirm    │
│  SecurityLogScreen  ← audit log viewer       │
│  AppLockSetupDialog ← PIN setup              │
│  BackupScreen       ← export/import buttons  │
├──────────────────────────────────────────────┤
│ ViewModel Layer                              │
│  SecurityLogVM     ← loads audit logs        │
│  BackupVM          ← drives export/import    │
├──────────────────────────────────────────────┤
│ Security Layer (NEW)                         │
│  AppLockManager    ← auth state + grace      │
│  EmergencyManager  ← emergency OFF logic     │
│  UninstallGuard    ← advisory notification   │
├──────────────────────────────────────────────┤
│ Backup Layer (NEW)                           │
│  BackupExporter    ← serialize + encrypt     │
│  BackupImporter    ← decrypt + restore       │
│  CryptoUtils       ← PBKDF2 + AES-256-GCM   │
├──────────────────────────────────────────────┤
│ Enforcement Layer                            │
│  RuleChangeGate    ← configurable delay      │
│  PolicyStore       ← read/write prefs        │
├──────────────────────────────────────────────┤
│ Data Layer                                   │
│  Room DB v7        ← security_audit_logs     │
│  SharedPreferences ← PIN hash, gate delay    │
└──────────────────────────────────────────────┘
```

### 4.2 App Lock Flow

```
User taps Shield tab / blocked apps / DNS protection
  → NavGraph checks AppLockManager.isLockEnabled
  → If enabled && !withinGracePeriod:
      → Show LockGateDialog
      → BiometricPrompt (or PIN fallback)
      → On success: AppLockManager.recordAuthSuccess(now)
      → Navigate to target screen
  → If disabled || withinGracePeriod:
      → Navigate directly
```

**Grace period:** Reuses `PrivateVault.authGraceSeconds` (default 30s, range 5-300s).
After authenticating, the user doesn't need to re-authenticate for `graceSeconds`.

**PIN storage:**
- PIN is hashed with PBKDF2-HMAC-SHA256 (100,000 iterations) + random 16-byte salt
- Hash + salt stored in SharedPreferences (not in AndroidKeyStore — PIN is a fallback for when biometric fails)
- PIN verification: re-derive hash from input + stored salt, compare

### 4.3 Emergency OFF Flow

```
User is in STRICT mode, everything locked
  → Taps "Emergency OFF" button (always visible in Shield, even when locked)
  → EmergencyOFFDialog appears:
      "This will disable ALL protection for the rest of this block.
       Hold to confirm (60 seconds)."
  → User holds button for 60 seconds
  → EmergencyManager:
      → policyStore.setActiveProfile(OFF)
      → policyStore.setDnsProtectionEnabled(false)
      → AppBlockerService.stop(context)
      → DnsVpnService.stop(context)
      → Log to SecurityAuditLogEntity(EMERGENCY_OFF, "User emergency-disabled all protection", now)
  → User can now use phone freely
  → Next scheduled block transition (Phase 4) will re-enable as scheduled
```

**Key principle:** The user is NEVER locked out. Emergency OFF is always available,
just intentionally inconvenient (60s hold). This is a focus tool, not a parental control.

### 4.4 Encrypted Backup Format (`.ffbackup`)

```
File layout:
  [4 bytes]   Magic: "FFBK"
  [2 bytes]   Format version: 0x0001
  [16 bytes]  Salt (random, for PBKDF2)
  [12 bytes]  IV (random, for AES-GCM)
  [N bytes]   AES-256-GCM ciphertext of JSON payload
  [16 bytes]  GCM authentication tag (appended by AES/GCM)
```

**JSON payload structure:**
```json
{
  "formatVersion": 1,
  "appVersion": "1.0.0",
  "dbVersion": 7,
  "exportedAt": 1732876800000,
  "sessions": [...],
  "timeBlocks": [...],           // Phase 4 calendar blocks with policy overrides
  "blockedApps": [...],
  "policyPrefs": { "active_profile": "STRICT", ... },
  "manualPolicySnapshot": { ... }, // Phase 4 PolicyBridge default state
  "privateDomainHashes": ["hex1", "hex2"],
  "privateBlockedApps": ["pkg1"],
  "securityAuditLogs": [...],
  "customAllowedDomains": { "hex": "domain", ... }
}
```

**Key derivation:**
```kotlin
fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKey {
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val spec = PBEKeySpec(passphrase, salt, 210_000, 256)
    val tmp = factory.generateSecret(spec)
    return SecretKeySpec(tmp.encoded, "AES")
}
```

**Why PBKDF2 and not Argon2:**
- `javax.crypto.SecretKeyFactory` ships with every Android. Zero dependencies.
- Argon2 would require BouncyCastle or a native lib (licensing + APK size concern).
- PBKDF2 with 210,000 iterations is OWASP-recommended for 2024+.
- GPLv3 compatible: uses only Android platform APIs.

### 4.5 Import Safety

- Import validates `formatVersion` and `dbVersion` before applying.
- If `dbVersion` > current app's DB version → reject with error: "Backup was created by a newer version of FocusForge."
- If `dbVersion` < current → apply Room migrations during import.
- Import behind app lock gate (must authenticate first).
- Import gives user choice: **Merge** (add to existing data) or **Replace** (wipe and restore).
- After import, all services are restarted to pick up new configuration.

---

## 5. Permissions

**No new Android permissions required.**

| Existing Permission/API | Used For |
|------------------------|----------|
| `androidx.biometric` | BiometricPrompt for app lock |
| `AndroidKeyStore` | Already used by PrivateVault for key storage |
| SAF (`ACTION_CREATE_DOCUMENT`, `ACTION_OPEN_DOCUMENT`) | File picker for backup export/import — no permission needed |
| `javax.crypto` (platform) | PBKDF2 + AES-256-GCM — no permission needed |

**Play Protect impact:** NONE. No new permissions, no new services, no Device Admin.

---

## 6. Battery / Memory Budget

| Item | Impact |
|------|--------|
| AppLockManager | In-memory state only. BiometricPrompt is system-managed. Zero background. |
| EmergencyManager | Event-driven, no background work. |
| UninstallGuard | Observes usage events only when STRICT is active. Same polling as AppBlockerService (no additional polling). |
| SecurityAuditLogDao | Standard Room inserts (< 10 events/day typical). |
| BackupExporter | One-time operation: read DB (~100KB typical), serialize JSON, encrypt. ~200ms on modern device. ~5MB peak RAM for large histories. |
| BackupImporter | Same as exporter in reverse. |
| CryptoUtils (PBKDF2) | 210,000 iterations takes ~300-500ms on modern ARM. One-time per export/import. |
| **Total additional** | **< 1 MB persistent RAM, < 500ms one-time crypto, zero background** |

---

## 7. Risks

| Risk | Severity | Mitigation |
|------|----------|------------|
| User forgets PIN | Medium | Biometric is primary; PIN is fallback. If both fail, user can clear app data (Android system always allows this). Emergency OFF works without auth. |
| PBKDF2 too slow on old devices | Low | 210k iterations takes ~1s worst case on API 26 devices. Show progress indicator. |
| Large backup file on old phones | Low | Typical backup is 50-200KB. Even 10,000 sessions ≈ 2MB encrypted. |
| Import corrupted file | Low | GCM authentication tag verifies integrity. Format version check prevents version mismatch. |
| User exports while timer is running | Low | Export captures current DB state. Running timer state (in-memory in TimerService) is not exported — this is by design (timer is ephemeral). |
| Play Protect flags | None | No new permissions, no Device Admin, no accessibility. Advisory uninstall guard only uses notifications. |

---

## 8. Sub-Steps with Phone Test Checklists

### Sub-step 5.1: Room migration + SecurityAuditLogEntity
- **Files:** `SecurityAuditLogEntity.kt`, `SecurityAuditLogDao.kt`, `AppDatabase.kt` (v7)
- **Unit test:** Migration 6→7 test, DAO insert/query test
- **Phone test:** N/A (data layer)

### Sub-step 5.2: CryptoUtils (PBKDF2 + AES-GCM)
- **Files:** `backup/CryptoUtils.kt`
- **Unit tests (critical):**
  - [ ] Encrypt then decrypt round-trip produces original plaintext
  - [ ] Wrong passphrase → decryption fails (AEADBadTagException)
  - [ ] Empty passphrase → still works (user's choice, not recommended)
  - [ ] Large payload (1MB) → encrypt/decrypt succeeds
  - [ ] Salt is random each time (two encryptions of same data produce different ciphertext)

### Sub-step 5.3: AppLockManager + PIN + biometric
- **Files:** `security/AppLockManager.kt`, `ui/security/AppLockSetupDialog.kt`, `ui/security/LockGateDialog.kt`
- **Build:** `assembleStandardDebug` must succeed
- **Phone test:**
  - [ ] Open Settings → enable app lock → set 4-digit PIN
  - [ ] Close and reopen Shield → biometric prompt appears
  - [ ] Authenticate → access granted
  - [ ] Wait longer than grace period → re-authentication required
  - [ ] Enter wrong PIN 3 times → show "try again" message (no lockout — focus tool, not security vault)
  - [ ] On device without biometric → PIN-only flow works
  - [ ] Android 12 (API 31): biometric + PIN both work

### Sub-step 5.4: EmergencyManager + Emergency OFF
- **Files:** `security/EmergencyManager.kt`, Emergency OFF UI in ShieldScreen
- **Phone test:**
  - [ ] Enable STRICT + app lock
  - [ ] Tap "Emergency OFF" → 60s hold-to-confirm dialog appears (no auth required)
  - [ ] Hold for 60 seconds → all protection disabled
  - [ ] Security log shows "Emergency OFF" entry with timestamp
  - [ ] Next scheduled block (Phase 4) re-enables protection

### Sub-step 5.5: Configurable RuleChangeGate delay
- **Files:** `RuleChangeGate.kt`, settings UI
- **Phone test:**
  - [ ] In STRICT → settings → change gate delay to 60s
  - [ ] Try to remove blocked app → 60s countdown (not 15s)
  - [ ] Change to 5min → 300s countdown
  - [ ] Setting is behind app lock gate

### Sub-step 5.6: BackupExporter + BackupImporter
- **Files:** `backup/BackupExporter.kt`, `backup/BackupImporter.kt`, `backup/BackupSchema.kt`, backup UI
- **Phone test:**
  - [ ] Add sessions, blocked apps, time blocks, DNS settings
  - [ ] Export → SAF file picker → choose location → enter passphrase → `.ffbackup` created
  - [ ] Clear app data (or use second device)
  - [ ] Import → SAF file picker → select `.ffbackup` → enter passphrase → data restored
  - [ ] Verify: sessions, blocked apps, time blocks, DNS settings all restored correctly
  - [ ] Wrong passphrase → "Incorrect passphrase" error
  - [ ] Corrupted file → "Invalid backup file" error
  - [ ] Backup from newer version → "Backup requires newer FocusForge version" error

### Sub-step 5.7: UninstallGuard (advisory)
- **Files:** `security/UninstallGuard.kt`
- **Phone test:**
  - [ ] STRICT mode active → go to Settings → Apps → FocusForge
  - [ ] Notification appears: "FocusForge is protecting your focus"
  - [ ] RELAXED/OFF mode → no notification
  - [ ] User can still uninstall freely (advisory only)

### Sub-step 5.8: SecurityLogScreen
- **Files:** `ui/security/SecurityLogScreen.kt`, `SecurityLogViewModel.kt`
- **Phone test:**
  - [ ] Perform emergency bypass, emergency OFF, profile switch, export
  - [ ] Open Security Log → all events listed with timestamps
  - [ ] Events are in reverse chronological order
  - [ ] No domain names or app names appear in log entries (privacy)
