# Phase 3.5 Proposal — STRICT / RELAXED Policy Upgrade

**Author:** FocusForge  
**Date:** 2026-11-29  
**Status:** DRAFT — awaiting approval  
**Room DB Version:** 5 → 5 (no migration needed)  
**New permissions:** NONE

---

## 1. Scope

Upgrade the existing `BlockingProfile` (OFF / RELAXED / STRICT) enforcement so each
profile level has **clearly differentiated, meaningful behavior** instead of near-identical
toggle states.

### 1.1 Must-Ship

| # | Feature | Layer |
|---|---------|-------|
| 3.5-A | **RELAXED profile definition** — App Shield active + DNS adult-core ON, distraction OFF, no schedule lock. User can freely toggle tiers and add/remove blocked apps. 5-min pause always available. | PolicyStore, UI |
| 3.5-B | **STRICT profile definition** — Everything in RELAXED, plus: distraction-tier ON (forced), change-gate delay on weakening actions (remove app, disable tier, switch from STRICT→lower), 5-min pause still available but logged. | PolicyStore, RuleChangeGate, UI |
| 3.5-C | **App category tags** — Tag each blocked app with a category (Social, Entertainment, Games, Productivity, Other) using `ApplicationInfo.category` (API 26+) + package-name heuristics. Display in blocked-apps list. | BlockedAppsViewModel, BlockedAppsScreen |
| 3.5-D | **Short-video app detection** — Heuristic list of known short-video packages (TikTok, YouTube Shorts via YouTube, Instagram Reels via Instagram, Snapchat Spotlight). Show a "⚡ Short-video" badge in blocked-apps picker. Standard flavor only (no accessibility service). | BlockedAppsViewModel |
| 3.5-E | **Game detection** — Use `ApplicationInfo.category == CATEGORY_GAME` (API 26+) plus package-name heuristics for known game launchers. Show "🎮 Game" badge. | BlockedAppsViewModel |
| 3.5-F | **Change-gate friction for STRICT** — When STRICT is active and user tries to: (a) remove a blocked app, (b) disable a DNS tier, (c) switch profile to RELAXED/OFF → show a 15-second countdown confirmation dialog. Private rules keep their existing 15s gate. | RuleChangeGate, ShieldScreen/ProtectionScreen |

### 1.2 Non-Goals

- No accessibility service (not even in `full` flavor for 3.5)
- No schedule-based automatic profile switching (that's Phase 4 — the calendar hub)
- No new Room tables or migrations
- No new Android permissions
- No new blocklist `.bin` files (reuse existing distraction.bin)
- No "timed pass" / temporary unblock (deferred to Phase 5 emergency path)
- No per-block policy overrides (that's Phase 4's PolicyBridge)

> **Relationship to Phase 4:** Phase 3.5 establishes the STRICT/RELAXED behavior
> differences and the change-gate delay. Phase 4's calendar then uses these profiles
> as building blocks — each time block type maps to a profile (DEEP→STRICT,
> SHALLOW→RELAXED, BREAK→OFF, SLEEP→STRICT). The gate delay from Phase 3.5
> automatically applies during DEEP/SLEEP blocks.

---

## 2. Files to Add / Change

### 2.1 Changed Files

| File | Change |
|------|--------|
| `data/model/PolicyModels.kt` | Add `AppCategoryTag` enum (SOCIAL, ENTERTAINMENT, GAMES, SHORT_VIDEO, PRODUCTIVITY, OTHER). Add `profileAllowsWeakening(): Boolean` helper on `BlockingProfile`. |
| `data/repository/PolicyStore.kt` | No structural changes. `deriveSnapshot()` already handles STRICT→DISTRACTION correctly. |
| `enforcement/RuleChangeGate.kt` | Add `requestWeakeningWithGate(profile, actionName, execute)` — if STRICT, shows 15s countdown; if RELAXED/OFF, executes immediately. Generalize existing `schedulePrivateRuleRemoval`. |
| `ui/blocker/BlockedAppsViewModel.kt` | Add `resolveAppCategory(packageName, ApplicationInfo): AppCategoryTag` using `appInfo.category` + package heuristics. Expose category in app list items. |
| `ui/blocker/BlockedAppsScreen.kt` | Show category badge chips (🎮 Game, ⚡ Short-video, 📱 Social, etc.) next to each app. Add filter chips to filter by category. |
| `ui/protection/ProtectionScreen.kt` | When STRICT: show "Distraction tier locked ON" with lock icon instead of toggle. |
| `ui/protection/ProtectionViewModel.kt` | Expose `isStrictMode` from PolicyStore. Gate tier toggles through `RuleChangeGate` when STRICT. |
| `ui/home/HomeScreen.kt` | Show current profile badge (STRICT/RELAXED/OFF) on App Shield card — already done. |

### 2.2 New Files

| File | Purpose |
|------|---------|
| `enforcement/AppCategoryResolver.kt` | `@Singleton` class: `fun resolve(packageName: String, context: Context): AppCategoryTag`. Uses `PackageManager.getApplicationInfo().category` + hardcoded heuristic maps for short-video and game packages. |
| `enforcement/ShortVideoPackages.kt` | Object with `val KNOWN_SHORT_VIDEO_PACKAGES: Set<String>` — TikTok variants, YouTube, Instagram, Snapchat, Likee, etc. |
| `enforcement/GamePackageHeuristics.kt` | Object with `val KNOWN_GAME_PREFIXES: Set<String>` — `com.supercell.`, `com.king.`, `com.miniclip.`, etc. |

---

## 3. Room Schema Changes

**None.** Phase 3.5 uses only SharedPreferences (PolicyStore) and in-memory categorization.
No new entities, no migration. Database stays at version 5.

---

## 4. Architecture Notes

### 4.1 Layer Map

```
┌─────────────────────────────────────────────┐
│ UI Layer (Compose)                          │
│  BlockedAppsScreen ← category badges        │
│  ProtectionScreen  ← STRICT tier lock       │
│  ShieldScreen      ← gate dialogs           │
├─────────────────────────────────────────────┤
│ ViewModel Layer                             │
│  BlockedAppsVM    ← AppCategoryResolver     │
│  ProtectionVM     ← RuleChangeGate check    │
├─────────────────────────────────────────────┤
│ Domain / Enforcement Layer                  │
│  RuleChangeGate   ← 15s countdown gate      │
│  AppCategoryResolver ← PackageManager query │
│  PolicyStore      ← deriveSnapshot (exists) │
├─────────────────────────────────────────────┤
│ Data Layer (unchanged)                      │
│  Room DB v5, SharedPreferences              │
└─────────────────────────────────────────────┘
```

### 4.2 When It Runs

- **AppCategoryResolver**: Called lazily when BlockedAppsViewModel loads the installed-apps list. Results cached in-memory per session. No background work.
- **RuleChangeGate**: Already a `@Singleton`. Extended with `requestWeakeningWithGate()` which is synchronous (shows dialog in UI) or uses existing coroutine countdown.
- **PolicyStore.deriveSnapshot()**: Already handles STRICT + DISTRACTION tier logic. No changes needed.

### 4.3 Data Flow for STRICT Gate

```
User taps "Remove app" in STRICT mode
  → ViewModel calls ruleChangeGate.requestWeakeningWithGate(STRICT, "Remove blocked app") { ... }
  → RuleChangeGate checks profile == STRICT
  → Returns gate requirement: COUNTDOWN_15S
  → UI shows ConfirmationCountdownDialog(15s)
  → User waits 15s → taps "Confirm"
  → execute() lambda runs → app removed
```

---

## 5. Permissions

**No new permissions required.** All features use existing APIs:

| API | Permission | Already Declared |
|-----|-----------|-----------------|
| `PackageManager.getApplicationInfo()` | `QUERY_ALL_PACKAGES` or `<queries>` | Yes (QUERY_ALL_PACKAGES in main manifest) |
| `ApplicationInfo.category` | None (API 26+) | N/A |

> **Note for S1:** `QUERY_ALL_PACKAGES` should be moved to `full` flavor manifest and replaced with `<queries>` + launcher intent in standard manifest. This is an S1 task, not Phase 3.5.

---

## 6. Battery / Memory Budget

| Item | Impact |
|------|--------|
| AppCategoryResolver | One-time PM query per app load, ~50ms for 100 apps. Cached in-memory. |
| Short-video/game heuristics | Static `Set<String>` lookups, O(1). Zero battery. |
| RuleChangeGate countdown | Reuses existing coroutine countdown. 1 coroutine, 15 ticks. Negligible. |
| **Total additional** | **< 1 MB RAM, < 50ms one-time CPU, zero background** |

---

## 7. Risks

| Risk | Severity | Mitigation |
|------|----------|------------|
| `ApplicationInfo.category` returns `CATEGORY_UNDEFINED` for many apps | Medium | Fall back to package-name heuristic map. Category is best-effort, not enforcement. |
| Short-video package list goes stale | Low | Heuristic list covers top 10 apps. Users can always manually block any app. |
| STRICT gate feels annoying to users | Low | 15s is short. Users chose STRICT voluntarily. Clear messaging in dialog: "STRICT mode: 15-second safety delay". |
| Play Protect flags | None | No new permissions, no new services, no SMS/accessibility. |

---

## 8. Sub-Steps with Phone Test Checklists

### Sub-step 3.5.1: AppCategoryResolver + heuristic files
- **Files:** `AppCategoryResolver.kt`, `ShortVideoPackages.kt`, `GamePackageHeuristics.kt`
- **Unit test:** Feed known packages → verify correct category assignment
- **Phone test:** N/A (pure logic)

### Sub-step 3.5.2: BlockedAppsScreen category badges
- **Files:** `BlockedAppsViewModel.kt`, `BlockedAppsScreen.kt`
- **Build:** `assembleStandardDebug` must succeed
- **Phone test:**
  - [ ] Open Shield → Blocked Apps list
  - [ ] See category badges (🎮, ⚡, 📱) next to known apps
  - [ ] YouTube shows "⚡ Short-video" badge
  - [ ] Any installed game shows "🎮 Game" badge

### Sub-step 3.5.3: STRICT gate on weakening actions
- **Files:** `RuleChangeGate.kt`, `BlockedAppsViewModel.kt` (gate call), `ProtectionViewModel.kt` (gate call)
- **Unit test:** Verify gate returns `COUNTDOWN_15S` when profile is STRICT, `IMMEDIATE` when RELAXED
- **Phone test:**
  - [ ] Set profile to STRICT
  - [ ] Try to remove a blocked app → see 15s countdown dialog
  - [ ] Wait 15s → "Confirm" appears → tap → app removed
  - [ ] Try to cancel during countdown → app stays blocked
  - [ ] Switch to RELAXED → remove app → no countdown, immediate

### Sub-step 3.5.4: STRICT locks distraction tier
- **Files:** `ProtectionScreen.kt`, `ProtectionViewModel.kt`
- **Build:** `assembleStandardDebug` must succeed
- **Phone test:**
  - [ ] Set profile to STRICT → go to DNS Protection
  - [ ] Distraction toggle shows "Locked ON" with lock icon
  - [ ] Switch to RELAXED → Distraction toggle becomes normal toggle
  - [ ] Switch to OFF → Distraction toggle OFF and toggleable

### Sub-step 3.5.5: Profile switch gate
- **Files:** `RuleChangeGate.kt`, UI that handles profile switching
- **Phone test:**
  - [ ] In STRICT mode → try switching to RELAXED → 15s countdown dialog
  - [ ] In STRICT mode → try switching to OFF → 15s countdown dialog
  - [ ] In RELAXED → switch to STRICT → immediate (strengthening = no gate)
  - [ ] In RELAXED → switch to OFF → immediate (no gate for RELAXED)
