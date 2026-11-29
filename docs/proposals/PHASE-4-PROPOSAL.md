# Phase 4 Proposal — Calendar Time Blocks, Tasks, Activities & Reviews (The Central Hub)

**Author:** FocusForge  
**Date:** 2026-11-29 (v3 — Phase 4.5 expansion: Overnight, Custom Categories, 3-Kind Flow, Sleep/Attendance/Task/Activity Flows, Full-Screen Reminders, History Reviews)  
**Status:** REVISED — ready for implementation  
**Room DB Version:** 5 → 6 (initial Phase 4) → 7 (Phase 4.5 expansion, exportSchema = true)  
**New permissions:** `SCHEDULE_EXACT_ALARM` (`maxSdkVersion="32"`, with inexact fallback on 33+); reuses existing `USE_FULL_SCREEN_INTENT` (no new permissions)

---

## 0. Vision

The calendar is **the brain of FocusForge**. Instead of users manually toggling Shield
profiles, DNS filters, and timers separately, they design their ideal day once — and
FocusForge enforces it automatically.

```
┌──────────────────────────────────────────────────────┐
│                   CALENDAR (Phase 4)                 │
│         "What should I be doing right now?"          │
│                                                      │
│  ┌────────┐   ┌────────┐   ┌────────┐   ┌────────┐  │
│  │ DEEP   │   │SHALLOW │   │ BREAK  │   │ SLEEP  │  │
│  │ WORK   │   │ WORK   │   │        │   │        │  │
│  └───┬────┘   └───┬────┘   └───┬────┘   └───┬────┘  │
│      │            │            │            │        │
│      ▼            ▼            ▼            ▼        │
│  ┌────────────────────────────────────────────────┐  │
│  │          ENFORCEMENT POLICY ENGINE             │  │
│  │                                                │  │
│  │  App Shield ◄── profile per block type         │  │
│  │  DNS Filter ◄── tier set per block type        │  │
│  │  Timer      ◄── auto-start / suggest           │  │
│  │  DND        ◄── silence per block type         │  │
│  └────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────┘
```

Each time block carries **its own enforcement policy** — which apps to block, which
DNS tiers to enable, whether to auto-start a timer, and whether to silence notifications.
The user designs their day like a Google Calendar, and FocusForge makes it happen.

---

## 1. Scope

### 1.1 Must-Ship

| # | Feature | Layer |
|---|---------|-------|
| 4-A | **TimeBlock entity with full policy** — Each block stores: name, purpose/description, task list (comma-separated text), block type (DEEP/SHALLOW/BREAK/SLEEP), day(s) of week, start/end time, plus per-block policy overrides: Shield profile, DNS tiers, timer mode, DND mode. | Room entity, migration 5→6 |
| 4-B | **Block Type presets with default policies** — Each type has sensible defaults that users can override per-block. See §3.3 for the full table. | `scheduling/BlockType.kt` |
| 4-C | **Google Calendar-style UI** — Weekly view with draggable time blocks as colored bars. Day view for detail. Tap empty slot to create. Tap existing block to edit. Long-press to delete. Time-slot grid (30-min increments). Color-coded by type. | `ui/calendar/` |
| 4-D | **Block editor** — Full-screen or bottom sheet editor: block name, purpose text, task names (chips), type picker, day-of-week multi-select, start/end time pickers (Material3 TimePicker), and an **Advanced** expandable section for per-block policy overrides (Shield profile, DNS tiers, blocked apps override, timer auto-start). | `ui/calendar/BlockEditorScreen.kt` |
| 4-E | **Occurrence engine** — Pure Kotlin: "what block is active NOW?", "what's the next transition?", conflict detection (overlapping blocks on same day). | `scheduling/OccurrenceEngine.kt` |
| 4-F | **Policy bridge** — When a block becomes active, its policy replaces the current enforcement state. When a block ends (and no next block), enforcement returns to the user's "default" (manual) policy. This is the central connection between calendar → Shield/DNS/Timer. | `scheduling/PolicyBridge.kt` |
| 4-G | **Block scheduler** — AlarmManager for transitions. Handles exact/inexact alarms, boot persistence, timezone changes. | `scheduling/BlockScheduler.kt` |
| 4-H | **Block transition UX** — When a block starts: notification with block name + purpose. For DEEP: "🟢 Deep Work: [name] — [purpose]. Tap to start timer." For BREAK: "☕ Break time! Relax." For SLEEP: "🌙 Sleep mode active." | `scheduling/BlockTransitionReceiver.kt` |
| 4-I | **Timer integration** — DEEP/SHALLOW blocks can auto-suggest starting a timer (notification action). Block duration pre-fills timer. If timer is already running, don't interfere. | TimerService integration |
| 4-J | **Home screen integration** — Show current/next block on home screen: "Now: Deep Work — Algorithms (2h remaining)" or "Next: Shallow Work at 2:00 PM". | HomeScreen, HomeViewModel |
| 4-K | **Navigation** — "Schedule" as the **3rd bottom nav tab** (between Timer and Shield), with CalendarToday icon. This positions it as the central bridge. | Screen.kt, NavGraph.kt |

### 1.2 Non-Goals

- No Google Calendar sync/import (local only; schema is sync-ready with `uuid`, `updatedAt`, `deviceId`, `deleted`)
- No drag-to-resize in v1 (tap to edit time range instead)
- No per-block custom blocked-app lists in v1 (uses the global blocked-apps list; block type controls whether Shield is active)
- No widget
- No conflict auto-resolution (prevent at creation time)

### 1.3 Phase 4.5 Expansion (v3 Additions)

1. **Overnight Blocks + 24-Hour Device Clock + Sleep Completion**:
   - Allow `endMinuteOfDay <= startMinuteOfDay` (when not equal) to represent overnight spans (e.g., Sleep `22:30 -> 06:30`). `OccurrenceEngine` evaluates both today's blocks and yesterday's overnight spillovers, prevents overnight overlaps, and renders split evening/morning bars in Weekly view.
   - Respect `DateFormat.is24HourFormat(context)` in all time pickers and labels (24h railway format when device is 24h, 12h AM/PM otherwise).
   - After a **SLEEP** block ends, prompt `"Good morning — did you complete your sleep as scheduled?"` with **Asleep time** and **Awake time** pickers to calculate and log actual sleep hours (`SleepLogEntity`).
2. **Custom Block Categories**:
   - Users can create custom block categories (`CustomBlockCategoryEntity`: name, emoji, color, default Shield/DNS/Timer/DND policy) alongside Deep Work, Shallow Work, Break, and Sleep.
3. **Monthly Calendar Navigation + Light-Mode Grid Fix**:
   - `MonthlyCalendarView` supports navigating to **previous/next months** (great for end-of-month planning).
   - Fix `WeeklyCalendarView` gridlines, column borders, and day headers so they have clear contrast in **Light Mode**.
4. **Zero-Friction 3-Kind Creation Flow (`Task | Event | Activity`)**:
   - `+` in Schedule opens a single sheet/screen with `Task | Event | Activity` chips at the top (defaults to last used).
   - **Task**: 1 required field (`"Objective"`). Collapsed `More`: due date, schedule into a block, link to activity, full-screen reminder time. Tasks without a date go to **Inbox**.
   - **Event**: Single title field, category (built-in or custom), repeat presets (`Every day`, `Weekdays`, `Weekends`, `Custom`), time window (supports overnight), quick duration chips (`30m`, `1h`, `2h`, `8h`), collapsed `Advanced Policy` (1-line summary), and under `More`: `"Counts toward activity"` + full-screen reminder time.
   - **Activity**: `Name` + `Goal` (`times per week | minutes per week` + stepper; skippable).
5. **Timer Auto-Start / Link + Full-Screen Reminder Pop-up**:
   - Scheduled `DEEP_WORK` / `SHALLOW_WORK` blocks can start a linked Focus Timer directly with pre-filled subject, duration, and `SessionType`.
   - Any Task, Event, or Activity can set a **full-screen reminder** time using a non-trampoline `PendingIntent.getActivity(...)` launching `ReminderPopupActivity` (using existing `USE_FULL_SCREEN_INTENT` + `AlarmManager`).
6. **Completion Flows (Optional, Neutral, Always Skippable)**:
   - **Event Attendance (`BlockRun.attendance`)**: After `DEEP_WORK` or `SHALLOW_WORK` ends, ask `Attended | Partly | Not attended` (pre-select `Attended` if a focus session ran `>= 50%` of the block; never nag; defaults to `UNANSWERED`). Auto-logs linked Activity idempotently when marked `Attended` or `Partly`.
   - **Task Completion**: Ticking a task (or ending a linked timer) opens a lightweight sheet with 3 optional inputs: `"What progressed?"`, `Status` (`Done | In progress | Blocked | Dropped`), `"Next action"` + `"Add as a new task"` toggle (default ON) creating a follow-up in Inbox, plus a prominent **Skip** button.
   - **Activity "Next goal?"**: When a week ends or goal is reached mid-week, show a dismissible in-app card (`Keep | +1 / +15m | Lower | Custom`), remembering dismissal per week.
7. **Schedule Tab Segmented UI + History Daily/Weekly/Monthly Reviews**:
   - Top segmented control inside **Schedule**: `Calendar | Tasks | Activities`. Calendar renders scheduled tasks as checkable chips inside their event card/detail.
   - **History** tab gains `Daily | Weekly | Monthly` review segmented tabs summarizing Deep/Shallow focus, Sleep hours, Block attendance, and Activity progress.
8. **Change Gate & Sync-Ready Room v7 Schema**:
   - `Task`, `TaskUpdate`, `Activity`, `ActivityLog` changes are **NEUTRAL** (instant). `Event` changes follow `RuleChangeGate`.
   - Room migration `6 -> 7` adds `custom_block_categories`, `block_runs`, `sleep_logs`, `tasks`, `task_updates`, `activities`, `activity_logs`, `activity_goal_history` and sync-ready columns (`uuid`, `updatedAt`, `deviceId`, `deleted`) across tables.

---

## 2. The Block Type System — How Each Type Controls Everything

This is the core architecture decision. Each block type defines **default enforcement
behavior** across all four control surfaces:

### 2.1 Block Type → Enforcement Matrix

| Control Surface | 🟢 DEEP WORK | 🟡 SHALLOW WORK | ⚪ BREAK | 🌙 SLEEP |
|----------------|-------------|-----------------|---------|---------|
| **App Shield profile** | STRICT | RELAXED | OFF | STRICT |
| **Blocked apps enforced?** | ✅ Yes (all in list) | ✅ Yes (all in list) | ❌ No | ✅ Yes (all in list) |
| **DNS: Adult Core** | ✅ ON | ✅ ON | ✅ ON (baseline safety) | ✅ ON |
| **DNS: Adult Extended** | User pref | User pref | User pref | ✅ ON (forced) |
| **DNS: Distraction** | ✅ ON (forced) | ❌ OFF | ❌ OFF | ✅ ON (forced) |
| **DNS: DoH Guard** | ✅ ON | ✅ ON | ✅ ON | ✅ ON |
| **Timer suggestion** | Auto-suggest DEEP timer (block duration) | Auto-suggest SHALLOW timer | None | None |
| **Notification silencing** | ✅ DND / NLS active | ❌ Off | ❌ Off | ✅ DND / NLS active |
| **Change gate delay** | Full (from Phase 3.5) | None (easy changes) | None | Full |
| **Color** | Teal/Emerald | Amber/Orange | Slate/Neutral | Indigo/Violet |
| **Icon** | 🧠 | 📋 | ☕ | 🌙 |

### 2.2 Per-Block Overrides (Advanced)

Users can override the defaults for any individual block. For example:
- A "Research" DEEP block might disable Distraction DNS (needs Wikipedia)
- A "Gym" BREAK block might enable App Shield (don't want phone distraction during workout)
- A "Wind-down" SLEEP block might set Shield to RELAXED (allow reading apps)

Overrides are stored as nullable fields on the TimeBlock entity. `null` = use block-type default.

---

## 3. Data Model

### 3.1 New Entity: `time_blocks`

```kotlin
@Entity(tableName = "time_blocks")
data class TimeBlockEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // --- Identity ---
    val name: String,                    // "Algorithms Study", "Email Sprint", "Lunch"
    val purpose: String = "",            // "Master graph algorithms for interview"
    val tasks: String = "",              // Comma-separated: "BFS,DFS,Dijkstra"
    val blockType: String,               // DEEP_WORK | SHALLOW_WORK | BREAK | SLEEP

    // --- Schedule ---
    val daysOfWeek: String,              // Comma-separated ISO days: "1,2,3,4,5" (Mon-Fri)
    val startMinuteOfDay: Int,           // 0..1439
    val endMinuteOfDay: Int,             // 0..1439 (must be > start; no overnight in v1)

    // --- Policy Overrides (null = use block-type default) ---
    val overrideShieldProfile: String? = null,     // STRICT | RELAXED | OFF | null
    val overrideDnsDistraction: Boolean? = null,    // true/false/null
    val overrideDnsAdultExtended: Boolean? = null,  // true/false/null
    val overrideTimerAutoSuggest: Boolean? = null,  // true/false/null
    val overrideDndEnabled: Boolean? = null,         // true/false/null

    // --- Metadata ---
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
```

### 3.2 SQL Schema

```sql
CREATE TABLE IF NOT EXISTS `time_blocks` (
    `id`                      INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `name`                    TEXT NOT NULL,
    `purpose`                 TEXT NOT NULL DEFAULT '',
    `tasks`                   TEXT NOT NULL DEFAULT '',
    `blockType`               TEXT NOT NULL,
    `daysOfWeek`              TEXT NOT NULL,
    `startMinuteOfDay`        INTEGER NOT NULL,
    `endMinuteOfDay`          INTEGER NOT NULL,
    `overrideShieldProfile`   TEXT,
    `overrideDnsDistraction`  INTEGER,
    `overrideDnsAdultExtended` INTEGER,
    `overrideTimerAutoSuggest` INTEGER,
    `overrideDndEnabled`      INTEGER,
    `isEnabled`               INTEGER NOT NULL DEFAULT 1,
    `createdAt`               INTEGER NOT NULL
);
```

### 3.3 Migration 5 → 6

```kotlin
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `time_blocks` (
                `id`                       INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name`                     TEXT NOT NULL,
                `purpose`                  TEXT NOT NULL DEFAULT '',
                `tasks`                    TEXT NOT NULL DEFAULT '',
                `blockType`                TEXT NOT NULL,
                `daysOfWeek`               TEXT NOT NULL,
                `startMinuteOfDay`         INTEGER NOT NULL,
                `endMinuteOfDay`           INTEGER NOT NULL,
                `overrideShieldProfile`    TEXT,
                `overrideDnsDistraction`   INTEGER,
                `overrideDnsAdultExtended` INTEGER,
                `overrideTimerAutoSuggest` INTEGER,
                `overrideDndEnabled`       INTEGER,
                `isEnabled`                INTEGER NOT NULL DEFAULT 1,
                `createdAt`                INTEGER NOT NULL
            )
        """.trimIndent())
    }
}
```

### 3.4 BlockType Enum

```kotlin
enum class BlockType(
    val displayName: String,
    val emoji: String,
    val defaultShieldProfile: BlockingProfile,
    val defaultDnsDistraction: Boolean,
    val defaultDnsAdultExtended: Boolean,
    val defaultTimerAutoSuggest: Boolean,
    val defaultDndEnabled: Boolean,
    val colorToken: Color  // maps to existing theme tokens
) {
    DEEP_WORK(
        displayName = "Deep Work",
        emoji = "🧠",
        defaultShieldProfile = BlockingProfile.STRICT,
        defaultDnsDistraction = true,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = true,
        defaultDndEnabled = true,
        colorToken = Emerald500   // existing teal/emerald
    ),
    SHALLOW_WORK(
        displayName = "Shallow Work",
        emoji = "📋",
        defaultShieldProfile = BlockingProfile.RELAXED,
        defaultDnsDistraction = false,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = true,
        defaultDndEnabled = false,
        colorToken = Amber500     // existing amber/orange
    ),
    BREAK(
        displayName = "Break",
        emoji = "☕",
        defaultShieldProfile = BlockingProfile.OFF,
        defaultDnsDistraction = false,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = false,
        defaultDndEnabled = false,
        colorToken = Slate400     // existing neutral
    ),
    SLEEP(
        displayName = "Sleep",
        emoji = "🌙",
        defaultShieldProfile = BlockingProfile.STRICT,
        defaultDnsDistraction = true,
        defaultDnsAdultExtended = true,
        defaultTimerAutoSuggest = false,
        defaultDndEnabled = true,
        colorToken = Violet500    // new: use Indigo600 from existing theme
    )
}
```

---

## 4. Architecture — The Policy Bridge

This is the critical piece: how the calendar controls the entire enforcement stack.

### 4.1 Full Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│                        USER'S CALENDAR                          │
│  ┌─────────┐ ┌──────────┐ ┌───────┐ ┌──────────┐ ┌─────────┐  │
│  │ 6-7 AM  │ │ 7-9 AM   │ │9-12PM │ │ 12-1 PM  │ │ 1-5 PM  │  │
│  │ 🌙Sleep │ │ 🧠Deep   │ │🧠Deep │ │ ☕Break  │ │ 📋Shall │  │
│  │         │ │"Algo     │ │"Build │ │ "Lunch"  │ │"Email   │  │
│  │         │ │ Study"   │ │ App"  │ │          │ │ Sprint" │  │
│  └────┬────┘ └────┬─────┘ └───┬───┘ └────┬─────┘ └────┬────┘  │
│       │           │           │           │            │        │
│       ▼           ▼           ▼           ▼            ▼        │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │              POLICY BRIDGE (new singleton)               │   │
│  │                                                          │   │
│  │  activeBlock: StateFlow<ResolvedBlock?>                  │   │
│  │  nextBlock:   StateFlow<ResolvedBlock?>                  │   │
│  │  blockCountdown: StateFlow<Duration?>                    │   │
│  │                                                          │   │
│  │  ResolvedBlock = TimeBlock + resolved policy overrides   │   │
│  │  (block-type defaults merged with per-block overrides)   │   │
│  └───────────┬──────────┬──────────┬──────────┬─────────────┘   │
│              │          │          │          │                  │
│    ┌─────────▼──┐ ┌─────▼─────┐ ┌─▼────────┐ ┌▼────────────┐   │
│    │PolicyStore │ │ DnsVPN    │ │ Timer    │ │ DND/NLS    │   │
│    │.setActive  │ │ .setTiers │ │ .suggest │ │ .enable    │   │
│    │ Profile()  │ │           │ │          │ │            │   │
│    └────────────┘ └───────────┘ └──────────┘ └────────────┘   │
└─────────────────────────────────────────────────────────────────┘
```

### 4.2 PolicyBridge — The Central Singleton

```kotlin
@Singleton
class PolicyBridge @Inject constructor(
    private val timeBlockRepository: TimeBlockRepository,
    private val policyStore: PolicyStore,
    private val blockScheduler: BlockScheduler,
    private val occurrenceEngine: OccurrenceEngine,
    @ApplicationContext private val context: Context
) {
    // What's happening NOW
    val activeBlock: StateFlow<ResolvedBlock?>
    val nextBlock: StateFlow<ResolvedBlock?>
    val blockCountdown: StateFlow<Duration?>   // time remaining in current block

    // "Default" policy = what user configured manually (used when no block is active)
    private val defaultPolicy: ManualPolicy

    /**
     * Called by BlockTransitionReceiver when a block starts or ends.
     * Also called on app start to sync with current time.
     */
    suspend fun syncWithCurrentTime() {
        val now = System.currentTimeMillis()
        val blocks = timeBlockRepository.getEnabledBlocks()
        val active = occurrenceEngine.activeBlockNow(blocks, now)

        if (active != null) {
            applyBlockPolicy(active)
        } else {
            restoreDefaultPolicy()
        }

        // Schedule alarm for next transition
        val nextTransition = occurrenceEngine.nextTransition(blocks, now)
        if (nextTransition != null) {
            blockScheduler.scheduleAt(nextTransition.triggerTimeMillis)
        }
    }

    /**
     * Resolve a TimeBlock's effective policy by merging
     * block-type defaults with per-block overrides.
     */
    fun resolvePolicy(block: TimeBlockEntity): ResolvedBlockPolicy {
        val type = BlockType.valueOf(block.blockType)
        return ResolvedBlockPolicy(
            shieldProfile = block.overrideShieldProfile?.let { BlockingProfile.valueOf(it) }
                ?: type.defaultShieldProfile,
            dnsDistraction = block.overrideDnsDistraction ?: type.defaultDnsDistraction,
            dnsAdultExtended = block.overrideDnsAdultExtended ?: type.defaultDnsAdultExtended,
            timerAutoSuggest = block.overrideTimerAutoSuggest ?: type.defaultTimerAutoSuggest,
            dndEnabled = block.overrideDndEnabled ?: type.defaultDndEnabled
        )
    }

    private suspend fun applyBlockPolicy(block: TimeBlockEntity) {
        val policy = resolvePolicy(block)
        policyStore.setActiveProfile(policy.shieldProfile)
        policyStore.setTierEnabled(PolicyTier.DISTRACTION, policy.dnsDistraction)
        policyStore.setTierEnabled(PolicyTier.ADULT_EXTENDED, policy.dnsAdultExtended)
        // Timer and DND handled via notifications / separate managers
    }
}
```

### 4.3 Data Flow: Block Transition

```
AlarmManager fires at 9:00 AM (start of "Algorithms Study" DEEP block)
  │
  ▼
BlockTransitionReceiver.onReceive(context, intent)
  │
  ├── PolicyBridge.syncWithCurrentTime()
  │     │
  │     ├── OccurrenceEngine.activeBlockNow(blocks, 9:00AM)
  │     │     → Returns: TimeBlock("Algorithms Study", DEEP_WORK, 9:00-12:00)
  │     │
  │     ├── PolicyBridge.resolvePolicy(block)
  │     │     → ResolvedBlockPolicy(STRICT, dnsDistraction=true, timer=true, dnd=true)
  │     │
  │     ├── PolicyStore.setActiveProfile(STRICT)
  │     ├── PolicyStore.setTierEnabled(DISTRACTION, true)
  │     ├── DnsVpnService restarts with new snapshot (reactive via StateFlow)
  │     ├── AppBlockerService enforces STRICT blocked-app list
  │     │
  │     └── OccurrenceEngine.nextTransition(blocks, 9:00AM)
  │           → 12:00 PM (end of this block / start of next)
  │           → BlockScheduler.scheduleAt(12:00PM)
  │
  └── Post notification:
        "🧠 Deep Work: Algorithms Study"
        "Master graph algorithms for interview"
        "Tasks: BFS, DFS, Dijkstra"
        [Start Timer (3h)] [Dismiss]
```

### 4.4 When No Block Is Active — Default Policy

When the user is **between blocks** (or has no blocks scheduled), FocusForge
falls back to the user's **manual configuration** — whatever they last set
in Shield and DNS Protection screens.

The PolicyBridge snapshots the manual state before applying a block policy,
and restores it when the block ends. This means:

- User sets Shield to RELAXED manually → between blocks, Shield stays RELAXED
- DEEP block starts → Shield automatically becomes STRICT
- DEEP block ends → Shield returns to RELAXED (the manual state)

```kotlin
data class ManualPolicySnapshot(
    val profile: BlockingProfile,
    val distractionEnabled: Boolean,
    val adultExtendedEnabled: Boolean,
    // ... other settings
)
```

Stored in SharedPreferences key `"manual_policy_snapshot"`.

---

## 5. Files to Add / Change

### 5.1 New Files

| File | Purpose | Lines (est.) |
|------|---------|-------------|
| **`data/local/entity/TimeBlockEntity.kt`** | Room entity with full policy fields | ~60 |
| **`data/local/dao/TimeBlockDao.kt`** | CRUD + Flow queries by day, enabled blocks | ~50 |
| **`data/repository/TimeBlockRepository.kt`** | Interface + impl wrapping DAO | ~60 |
| **`scheduling/BlockType.kt`** | Enum with default policies per type | ~60 |
| **`scheduling/OccurrenceEngine.kt`** | Pure logic: activeBlockNow, nextTransition, overlap check | ~150 |
| **`scheduling/PolicyBridge.kt`** | Central singleton bridging calendar → enforcement | ~200 |
| **`scheduling/BlockScheduler.kt`** | AlarmManager wrapper with exact/inexact handling | ~100 |
| **`scheduling/BlockTransitionReceiver.kt`** | BroadcastReceiver for alarm → PolicyBridge | ~80 |
| **`scheduling/ResolvedBlockPolicy.kt`** | Data class for merged block-type + override policy | ~30 |
| **`ui/calendar/CalendarScreen.kt`** | Main weekly/day calendar view | ~300 |
| **`ui/calendar/CalendarViewModel.kt`** | ViewModel: loads blocks, CRUD, overlap validation | ~200 |
| **`ui/calendar/WeeklyCalendarView.kt`** | Google Calendar-style weekly grid with block bars | ~350 |
| **`ui/calendar/DayDetailView.kt`** | Day view: vertical timeline with block cards | ~200 |
| **`ui/calendar/BlockEditorScreen.kt`** | Full-screen editor: name, purpose, tasks, type, schedule, advanced policy | ~400 |
| **`ui/calendar/BlockTypeSelector.kt`** | Visual type picker with color-coded cards | ~80 |
| **`ui/calendar/TaskChipInput.kt`** | Chip input for task names (comma-to-chip) | ~60 |
| **`ui/calendar/TimeRangePicker.kt`** | Material3 start/end time picker | ~80 |
| **`ui/calendar/DayOfWeekSelector.kt`** | Multi-select day chips (Mon-Sun) | ~50 |

### 5.2 Changed Files

| File | Change |
|------|--------|
| `data/local/AppDatabase.kt` | Add `TimeBlockEntity`, bump v6, `MIGRATION_5_6`, `timeBlockDao()` |
| `di/AppModule.kt` | Provide `TimeBlockDao`, `PolicyBridge`, `BlockScheduler`, `OccurrenceEngine` |
| `di/RepositoryModule.kt` | Bind `TimeBlockRepository` |
| `ui/navigation/Screen.kt` | Add `Screen.Schedule` (3rd position, CalendarMonth icon) |
| `ui/navigation/NavGraph.kt` | Add calendar + block editor routes |
| `ui/navigation/BottomNavBar.kt` | Insert Schedule tab at position 3 (Home, Timer, **Schedule**, Shield, History) |
| `enforcement/ProfileScheduler.kt` | Replace stub → delegate to PolicyBridge.syncWithCurrentTime() |
| `receiver/BootCompletedReceiver.kt` | On boot: `PolicyBridge.syncWithCurrentTime()` + `BlockScheduler.reschedule()` |
| `ui/home/HomeScreen.kt` | Add "Current Block" / "Next Block" card below focus trend |
| `ui/home/HomeViewModel.kt` | Observe `PolicyBridge.activeBlock` and `nextBlock` |
| `data/model/PolicyModels.kt` | Remove `reservedTriggerProfileId` and `reservedRestProfileConfig` from PolicySnapshot (replaced by PolicyBridge) |
| `service/TimerService.kt` | Add `suggestTimer(durationMinutes, sessionType)` static method for block auto-suggest |

---

## 6. UI Design — Google Calendar Style

### 6.1 Weekly Calendar View

```
┌─────────────────────────────────────────────────────────┐
│  ← Week of Nov 29 - Dec 5, 2026 →        [+ Add Block] │
├─────┬───────┬───────┬───────┬───────┬───────┬───────────┤
│     │  Mon  │  Tue  │  Wed  │  Thu  │  Fri  │  Sat/Sun  │
├─────┼───────┼───────┼───────┼───────┼───────┼───────────┤
│ 6AM │ 🌙   │ 🌙   │ 🌙   │ 🌙   │ 🌙   │           │
│     │ Sleep │ Sleep │ Sleep │ Sleep │ Sleep │           │
│ 7AM │       │       │       │       │       │           │
│ 8AM │ ┌───┐ │ ┌───┐ │ ┌───┐ │ ┌───┐ │ ┌───┐ │           │
│     │ │🧠 │ │ │🧠 │ │ │🧠 │ │ │🧠 │ │ │🧠 │ │           │
│ 9AM │ │Algo│ │ │DSA │ │ │Algo│ │ │DSA │ │ │Algo│ │           │
│     │ │    │ │ │    │ │ │    │ │ │    │ │ │    │ │           │
│10AM │ │    │ │ │    │ │ │    │ │ │    │ │ │    │ │           │
│     │ └───┘ │ └───┘ │ └───┘ │ └───┘ │ └───┘ │           │
│11AM │       │       │       │       │       │           │
│12PM │ ☕   │ ☕   │ ☕   │ ☕   │ ☕   │           │
│     │ Lunch │ Lunch │ Lunch │ Lunch │ Lunch │           │
│ 1PM │ ┌───┐ │ ┌───┐ │ ┌───┐ │ ┌───┐ │ ┌───┐ │           │
│     │ │📋 │ │ │📋 │ │ │📋 │ │ │📋 │ │ │📋 │ │           │
│ 2PM │ │Email│ │ │Email│ │ │Email│ │ │Email│ │ │Email│ │           │
│     │ └───┘ │ └───┘ │ └───┘ │ └───┘ │ └───┘ │           │
│ 3PM │       │       │       │       │       │           │
└─────┴───────┴───────┴───────┴───────┴───────┴───────────┘
```

- **Color bars** fill the time slot: Teal=DEEP, Amber=SHALLOW, Gray=BREAK, Indigo=SLEEP
- **Tap empty slot** → opens BlockEditor with pre-filled day and time
- **Tap block** → opens BlockEditor to edit
- **Week navigation** via swipe left/right or arrows
- **Current time indicator** — red horizontal line showing "now" (like Google Calendar)
- **Active block highlighted** with a subtle glow/border

### 6.2 Block Editor (Full Screen)

```
┌─────────────────────────────────────────┐
│ ← Edit Block                    [Save] │
├─────────────────────────────────────────┤
│                                         │
│  Block Type:                            │
│  ┌──────┐ ┌──────┐ ┌──────┐ ┌──────┐  │
│  │ 🧠   │ │ 📋   │ │ ☕   │ │ 🌙   │  │
│  │ Deep │ │Shall.│ │Break │ │Sleep │  │
│  │██████│ │      │ │      │ │      │  │
│  └──────┘ └──────┘ └──────┘ └──────┘  │
│                                         │
│  Name: [Algorithms Study          ]    │
│                                         │
│  Purpose: [Master graph algorithms]    │
│                                         │
│  Tasks:                                 │
│  [BFS] [DFS] [Dijkstra] [+ Add]       │
│                                         │
│  Schedule:                              │
│  Days: [Mon][Tue][Wed][Thu][Fri]       │
│  Start: [08:00 AM]  End: [11:00 AM]   │
│                                         │
│  ▼ Advanced (Policy Overrides)          │
│  ┌─────────────────────────────────┐   │
│  │ Shield: [Use default: STRICT ▼] │   │
│  │ DNS Distraction: [Default: ON] │   │
│  │ Timer auto-suggest: [Default]  │   │
│  │ Silence notifications: [ON]    │   │
│  └─────────────────────────────────┘   │
│                                         │
│  [Delete Block]                         │
└─────────────────────────────────────────┘
```

### 6.3 Home Screen — Current Block Card

```
┌───────────────────────────────────────┐
│ 🧠 NOW: Deep Work                    │
│ Algorithms Study                      │
│ "Master graph algorithms"             │
│ Tasks: BFS, DFS, Dijkstra           │
│ ████████████░░░░ 1h 23m remaining    │
│                                       │
│ ⏭ NEXT: ☕ Lunch Break at 12:00 PM  │
└───────────────────────────────────────┘
```

---

## 7. Permissions

| Permission | API Level | Behavior | Justification |
|-----------|-----------|----------|---------------|
| `SCHEDULE_EXACT_ALARM` | 31+ | Normal on 31-32 (auto). Special on 33+. | Precise block transitions. |

**Strategy:** Declare with `android:maxSdkVersion="32"`. On API 33+, use inexact alarms
(`setAndAllowWhileIdle`) with up to ~10 min drift. Show in-app note if transitions arrive
late. This avoids Play Store policy requirements for `SCHEDULE_EXACT_ALARM` on API 33+.

**Play Protect impact:** NONE. `SCHEDULE_EXACT_ALARM` is not on Play Protect's block list.

**Manifest:**
```xml
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM"
    android:maxSdkVersion="32" />
```

**BlockTransitionReceiver manifest registration:**
```xml
<receiver
    android:name=".scheduling.BlockTransitionReceiver"
    android:exported="false" />
```

---

## 8. Alarm Scheduling — Android 12+ Handling

```kotlin
fun scheduleNextTransition(triggerAtMillis: Long) {
    val intent = Intent(context, BlockTransitionReceiver::class.java)
    val pi = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE_BLOCK_TRANSITION,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val am = context.getSystemService<AlarmManager>()!!

    when {
        // API 26-30: exact alarms work freely
        Build.VERSION.SDK_INT < 31 -> {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
        // API 31-32: SCHEDULE_EXACT_ALARM is auto-granted
        Build.VERSION.SDK_INT <= 32 -> {
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
        // API 33+: we don't declare the permission, use inexact
        else -> {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }
}
```

---

## 9. Battery / Memory Budget

| Item | Impact |
|------|--------|
| PolicyBridge | In-memory singleton. 3 StateFlows. < 1 KB. |
| OccurrenceEngine | Pure computation on <30 blocks. O(n). <1ms. |
| AlarmManager | 1 alarm (next transition). System-managed. |
| BlockTransitionReceiver | 2-8 fires/day typical. ~50ms each. |
| Room TimeBlock queries | Small table (<30 rows). Flow-cached. |
| Calendar UI | Standard Compose Canvas for grid. No continuous rendering. |
| **Total** | **< 2 MB RAM, 1 alarm, ~50ms per transition, negligible battery** |

---

## 10. Risks

| Risk | Severity | Mitigation |
|------|----------|------------|
| Inexact alarms drift up to 10-15 min on API 33+ | Medium | Document clearly. Most users won't notice ±10 min on block boundaries. Can add exact-alarm opt-in later. |
| Doze delays alarm while phone sleeping | Medium | `setAndAllowWhileIdle` penetrates Doze but with rate limits (~1/9min). For typical 2-8 transitions/day, well within limits. |
| Block transition during active timer | Low | PolicyBridge checks `TimerService.timerState`. If timer running, don't auto-suggest new timer. Policy changes still apply (Shield/DNS). |
| Overlap detection edge cases | Low | OccurrenceEngine prevents overlaps at creation. Same-minute boundaries (end of one = start of next) are allowed. |
| No overnight blocks | Medium | v1 limitation. Document: "Create separate evening and morning blocks." Phase 6+ adds overnight spanning. |
| 5 bottom nav tabs feels crowded | Low | Standard Material3 supports 5 tabs. Google Maps, YouTube, etc. use 5. Icons are distinct. |
| PolicyBridge restore after block fails | Low | ManualPolicySnapshot stored in SharedPreferences. Even on crash, next app launch calls syncWithCurrentTime(). |

---

## 11. Sub-Steps with Phone Test Checklists

### Sub-step 4.1: Room migration + entity + DAO + repository + BlockType enum
- **Files:** `TimeBlockEntity.kt`, `TimeBlockDao.kt`, `TimeBlockRepository.kt`, `BlockType.kt`, `ResolvedBlockPolicy.kt`, `AppDatabase.kt` (v6, migration)
- **Unit test:** Migration 5→6, DAO CRUD, BlockType default resolution
- **Phone test:** N/A (data layer only)

### Sub-step 4.2: OccurrenceEngine (pure logic, heavily tested)
- **Files:** `scheduling/OccurrenceEngine.kt`
- **Unit tests (critical — this is the scheduling brain):**
  - [ ] `activeBlockNow()`: Mon 9:30 AM with Mon 9-12 DEEP block → returns block
  - [ ] `activeBlockNow()`: Mon 8:59 AM with Mon 9-12 DEEP block → returns null
  - [ ] `activeBlockNow()`: Mon 12:00 PM with Mon 9-12 DEEP block → returns null (end exclusive)
  - [ ] `nextTransition()`: Mon 8:00 AM → next is Mon 9:00 AM (block start)
  - [ ] `nextTransition()`: Mon 10:00 AM (inside block) → next is Mon 12:00 PM (block end)
  - [ ] `nextTransition()`: Fri 6:00 PM, next block is Mon 8:00 AM → wraps week
  - [ ] `hasOverlap()`: Mon 9-12 + Mon 11-14 → true
  - [ ] `hasOverlap()`: Mon 9-12 + Mon 12-14 → false (adjacent OK)
  - [ ] `hasOverlap()`: Mon 9-12 + Tue 9-12 → false (different days)
  - [ ] Disabled blocks excluded from all queries
  - [ ] Blocks on multiple days (Mon-Fri) checked for each day

### Sub-step 4.3: PolicyBridge + BlockScheduler + BlockTransitionReceiver
- **Files:** `PolicyBridge.kt`, `BlockScheduler.kt`, `BlockTransitionReceiver.kt`
- **Manifest:** Register `BlockTransitionReceiver` with `android:exported="false"`
- **Unit test:** PolicyBridge.resolvePolicy() with various override combinations
- **Phone test:**
  - [ ] Create a DEEP block starting 2 minutes from now
  - [ ] Wait → alarm fires → Shield switches to STRICT → DNS distraction turns ON
  - [ ] Notification: "🧠 Deep Work: [name]" with "Start Timer" action
  - [ ] Tap "Start Timer" → opens timer pre-filled with block duration
  - [ ] Block ends → Shield returns to previous manual state
  - [ ] Override: Create DEEP block with `overrideShieldProfile=RELAXED` → verify RELAXED (not STRICT)
  - [ ] Reboot → next transition still fires

### Sub-step 4.4: Calendar UI — Weekly View
- **Files:** `CalendarScreen.kt`, `CalendarViewModel.kt`, `WeeklyCalendarView.kt`
- **Build:** `assembleStandardDebug` must succeed
- **Phone test:**
  - [ ] Navigate to Schedule tab (3rd tab)
  - [ ] See empty weekly calendar grid with time labels (6AM-11PM)
  - [ ] Current time red line visible at correct position
  - [ ] Swipe left/right to navigate weeks
  - [ ] Week label shows correct date range

### Sub-step 4.5: Calendar UI — Block Editor
- **Files:** `BlockEditorScreen.kt`, `BlockTypeSelector.kt`, `TaskChipInput.kt`, `TimeRangePicker.kt`, `DayOfWeekSelector.kt`
- **Phone test:**
  - [ ] Tap empty slot on Monday 9AM → editor opens with Monday + 9:00 pre-filled
  - [ ] Select "Deep Work" type → teal highlight
  - [ ] Enter name: "Algorithms Study"
  - [ ] Enter purpose: "Master graph algorithms"
  - [ ] Add tasks: type "BFS" + comma → chip appears. Add "DFS", "Dijkstra"
  - [ ] Select days: Mon, Wed, Fri
  - [ ] Set end time: 12:00 PM
  - [ ] Save → blocks appear on Mon, Wed, Fri columns as teal bars
  - [ ] Tap block → editor opens with all data pre-filled
  - [ ] Open Advanced → see Shield: STRICT (default), DNS Distraction: ON (default)
  - [ ] Override Shield to RELAXED → save → verify override works at transition
  - [ ] Try to create overlapping block → error message shown

### Sub-step 4.6: Calendar UI — Day Detail View
- **Files:** `DayDetailView.kt`
- **Phone test:**
  - [ ] Tap day header (e.g., "Mon") → switches to day detail view
  - [ ] See vertical timeline with block cards showing full details (name, purpose, tasks)
  - [ ] Tap block card → opens editor
  - [ ] Back → returns to weekly view

### Sub-step 4.7: Home Screen integration
- **Files:** `HomeScreen.kt`, `HomeViewModel.kt`
- **Phone test:**
  - [ ] With active DEEP block → Home shows "🧠 NOW: Deep Work — Algorithms Study" card
  - [ ] Shows remaining time with progress bar
  - [ ] Shows tasks
  - [ ] Shows "Next: ☕ Lunch Break at 12:00 PM"
  - [ ] No active block → card shows "No scheduled block" or is hidden

### Sub-step 4.8: Full integration test
- **Phone test (manual, end-to-end):**
  - [ ] Design a full day: Sleep (11PM-7AM), Deep (8-11AM), Break (11-12PM), Shallow (12-3PM), Break (3-4PM), Deep (4-6PM)
  - [ ] Fast-forward by creating blocks with start times close to now
  - [ ] Verify: each transition switches Shield profile correctly
  - [ ] Verify: DEEP block → distraction DNS ON, DND ON
  - [ ] Verify: BREAK block → Shield OFF, distraction DNS OFF, DND OFF
  - [ ] Verify: SHALLOW block → Shield RELAXED, distraction DNS OFF
  - [ ] Verify: timer suggestion notification on DEEP/SHALLOW
  - [ ] Verify: no timer suggestion on BREAK/SLEEP
  - [ ] Kill app → transitions still fire
  - [ ] Reboot → transitions still fire
  - [ ] Android 12 (API 31): exact alarms work, all transitions on time
