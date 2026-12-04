# KoorVaal — Complete End-to-End Test Checklist (v1.3.0)

Use this checklist to test every feature of **KoorVaal** before shipping to testers or Play Store.

---

## 1. Installation, Branding & Permissions
- [ ] **Android 12+ Clean Install:** Install `app-standard-release.apk` (`CN=KoorVaal`, ~5 MB) from **My Files / Downloads** on Android 12 (and Android 13–15). Confirm it installs cleanly without hanging at 25%.
- [ ] **App Name & Icon:** Launcher shows **KoorVaal** with the new emerald checkmark-arc logo.
- [ ] **Top-Left Notification Icon:** Active notifications (Timer, App Shield, DNS Shield, Reminders) show the clean KoorVaal checkmark-arc silhouette (no old shield-inside-clock icon).
- [ ] **Permissions Screen:** Usage Access, Display Over Other Apps, Notifications, and Battery Optimization Exemption can be granted and refresh automatically on return.
---

## 2. Onboarding, Profile Name & Encrypted Backup/Restore
- [ ] **4-Step KoorVaal Setup Onboarding:** Complete **KoorVaal Setup (1/4 – 4/4)**:
  - [ ] **Step 1 (What You Do & Name):** Pick your role (`Student`, `Deep Builder`, `Creator`, `Working Pro`, `Discipline`, or custom role) and enter your name.
  - [ ] **Step 2 (Settings to Turn On):** Verify the 4 essential Android settings checklist (**Notifications**, **Usage Access**, **Display Over Other Apps**, **Battery Unrestricted**) with live `ON` badges that auto-refresh on return.
  - [ ] **Step 3 & 4:** Preview Streak Levels, test direct buttons to Schedule / 15m Starter Deep Focus, and review Strict Lock & Sanctuary rules.
- [ ] **Profile Name & Role Everywhere:** Confirm your entered name (NOT `"Friend"`) appears on Home (`Welcome, <Name>`), Reminders, App-Block pop-ups, Session Completion, and Share Cards — highlighted in bold vibrant color.
- [ ] **Scheduled Auto-Backup Time & `.kvbak`:** Tap your name on Home → toggle **Daily Auto-Backup (AES-256)**, tap **Scheduled Backup Time** to pick a custom `HH:mm` time, and tap **Save Timestamped .kvbak** to `Downloads/KoorVaal/`.
- [ ] **`koorvaal.json` Smart Vault (Overwrite, Encrypt, Restore, Delete):**
  - [ ] Toggle **Encrypt koorvaal.json (AES-256)** ON/OFF and tap **Export / Update koorvaal.json** → confirm it writes to `Downloads/KoorVaal/koorvaal.json` and updates that same file in place (no `(1)` duplicates) when `koorvaal.json` already exists.
  - [ ] Tap **Restore** on the `koorvaal.json` card (or **Import Any File** for `.kvbak`/`.json`) and confirm Time Blocks, Tasks, Activities, Sessions, and Name restore without duplicates.
  - [ ] Tap **Delete File** → confirm dialog deletes `Downloads/KoorVaal/koorvaal.json` and refreshes status.
---

## 3. Home Screen, Streak Vault & Widgets
- [ ] **15m+ Effort Streak Rule:** Confirm quick 1-minute or 10-second test sessions do **not** increment the streak; completing a **15m+ Deep Focus Time Block** or **15m+ logged Activity** earns a streak day.
- [ ] **Glowing Emerald Flame & Tap-to-Open Vault:** Tap the Emerald Streak pill or Streak Card to open the **Streak & Focus Vault**, verifying all 5 revealed Streak Level flame badges (`1d, 7d, 30d, 100d, 365d`), break-penalty highlight, and **Real Focus Hour Badges** (`5h, 10h, 25h, 50h, 70h, 100h, 1,000h, 10,000h`).
- [ ] **7-Day Weekly Streak Window (`M T W T F S S`):** Today's day is highlighted; completed days glow in emerald green.
- [ ] **Glassmorphic Widgets & Simple-Tap Activity Counts:**
  - [ ] On Home, tap the **Widgets & Quick Tap** glassmorphic card (or open **Widgets Studio**) and tap `+1` / `+15m` on activities to verify live count increments.
  - [ ] Pin **KoorVaal Focus & Streak** and **KoorVaal Quick Studio** widgets to your Android home screen; verify frosted-emerald glassmorphism, live activity count (`+1 Name (3/5)` or `+15m Name`), and deep-link buttons work.
- [ ] **Accountability Banner:** When blocks were skipped in the last 7 days, Home shows `⚠️ N skipped block(s) this week` with **Recover Now →**.
- [ ] **Light & Dark Mode:** Toggle system Light/Dark mode and verify crisp borders, padding, and contrast across Home, Schedule, Timer, Shield, and History.
---

## 4. Focus Timer & Multi-Cycle Pomodoro
- [ ] **Scroll Wheel & Typed Input:** Set custom hours, minutes, and **seconds alone** (e.g., `10s`) via Wheel or Type mode; verify countdown runs and completes accurately.
- [ ] **Focus + Break Intervals (Pomodoro):**
  - [ ] Select a preset (e.g., `25m + 5m` or `15m + 2m`).
  - [ ] Customize **Focus Sessions** (`1..12`) and **Breaks** (`0..12`).
  - [ ] Start timer and verify UI keeps the actual time-block name (`Subject`) while showing `Focus 1/4` pill and `Started: HH:mm • Ends: HH:mm`.
  - [ ] Auto-transition to break shows Sky Blue ring (`BREAK • <NAME>`) and `Break 1/3` pill (never labeled as Deep Focus), then auto-transitions to `Focus 2/4`.
  - [ ] Confirm final completion screen launches after the final focus session and logs focus-only duration without duplicating hours.
- [ ] **Custom Sound / Vibration:** Test Default Sound, Custom Music picker, and Vibration-only alert modes.
- [ ] **Duolingo-Style Completion Celebration:** After finishing a session, confirm the bouncing `🔥` streak card, animated streak count, and `M T W T F S S` weekly window appear, plus your bold personalized completion message.
- [ ] **Save Now / Save Later / Discard:** Verify saving logs the session to History and updates Today's Focus minutes & Streak.
---

## 5. Schedule: Time Blocks, Tasks & Activities
### 5A. Time Blocks
- [ ] **Create & Edit Headers:** New block shows **New Time Block**; editing shows **Edit Time Block**.
- [ ] **Categories & Custom Categories:** Select Deep, Shallow, Break, Short Break, Sleep, or create a Custom Category with emoji; long-press custom category to edit/delete.
- [ ] **Overlap Toggle:** Confirm overlapping blocks are blocked by default, and allowed when **Allow overlapping time blocks** is toggled ON.
- [ ] **Specific-Date & Today-Only Blocks:** Create a block for a specific date (`yyyy-MM-dd`) and confirm it appears **only** on that exact date in Day & Monthly views.
- [ ] **Creation-Date Filtering:** Confirm a newly created recurring block does **not** appear on past dates in the Monthly calendar before its creation date.
- [ ] **Existing Tasks in Block:** On Time Block page 1, tap existing open Task chips (`+ <task>`) to attach them to the block.
- [ ] **Optional Place Field:** Enter a Place (e.g., `Study Desk`) on Time Block, Task, and Activity.
- [ ] **Pomodoro on Time Block:** Set `25m / 5m` on a Time Block, start timer from the block, and confirm it runs 25m focus + break cycles (and auto-stops when the block ends).
- [ ] **Strict Running Block Rule:** While a Strict Time Block is actively running, confirm you **cannot** edit/delete that running block itself, but you **can** create new blocks (even overlapping), tasks, activities, or skip other days.

### 5B. Block Start, Status & Skip Accountability
- [ ] **Explicit Start Tracking:** Active block shows `Not started yet` until `Start Timer` or Reminder `Start Now` is tapped, then flips to `▶ Started`.
- [ ] **Status Badges:** Day detail view shows `✓ Completed`, `◐ Partial`, `✕ Skipped`, or `⏭ Skipped: <reason>`.
- [ ] **Mandatory Skip Reason:** Tapping **Skip Today** opens the reason dialog (`Rescheduled to later`, `Health / Emergency`, `Completed earlier`, or custom ≥ 5 chars).
- [ ] **Monthly Skip View & Legacy Preservation:** Monthly calendar cells show `⏭` / red dots for skipped days/blocks and preserve any previously skipped dates.

### 5C. Tasks
- [ ] **Create, Edit & Delete:** Creating shows **New Task**; editing shows **Edit Task**.
- [ ] **Due Date Badges:** Overdue, Due Today, and Upcoming due-date pills display clearly.
- [ ] **Delete Confirmation (YES/NO):** Deleting asks *"Do you want to keep the completion status & history?"* with **Yes, Keep**, **No**, and **Cancel**.

### 5D. Activities
- [ ] **Create, Edit & Delete:** Editing shows **Edit Activity**.
- [ ] **Place & One-Tap Units:** Test quick place chips (`Study Desk`, `Gym`, etc.) and one-tap units (`times`, `pages`, `chapters`, `topics`, `meters`, `litres`, `min`).
- [ ] **Day-1 UX & Yesterday View:** Newly created daily activity shows *"Ready for your first step"* + **Start Now** (no false `"Yesterday: Missed"` on Day 1); multi-day daily activity shows Yesterday's status.
- [ ] **Daily / Weekly / Monthly Goals & Reviews:** Hit a goal and verify the **Weekly Review / Monthly Review** next-goal card appears.
- [ ] **Delete Confirmation (YES/NO):** Deleting asks whether to keep past status & logs (**Yes, Keep** / **No**).
---

## 6. Reminders, Exact Timing & Full-Screen Pop-Ups
- [ ] **Exact-Second Alarm Trigger (0s Drift):** Schedule a reminder 1–2 minutes ahead (both Full-Screen and Notification-Only) and confirm it triggers at `:00` without a 1–2 minute Doze delay.
- [ ] **Delay 5m Snooze:** On `ReminderPopupActivity`, tap **Delay 5m (Remind Until Ready)** and confirm the reminder re-fires 5 minutes later.
- [ ] **Wake-Up Sleep Reminder & Guard:** Schedule an overnight Sleep block (`11:45 PM – 6:28 AM`) and confirm the Sleep Tracker does **not** pop up before 6:28 AM, and posts a wake-up notification at 6:28 AM.
- [ ] **Weekly Grid Full Scroll & Dense Overlap Layout:** Open Schedule → **Weekly** view, scroll down to `11 PM / 12 AM` (confirm no ugly bottom gap), and test both a single block (full column width) and **10 overlapping blocks** in the same hour (confirm clean primary lane + `+9` overflow badge that opens the full list on tap).
- [ ] **Notification-Only Mode:** Enable **Notification only** on a block/task and confirm it posts a notification instead of a full-screen pop-up.
- [ ] **Auto-Start Timer:** Enable **Auto-start timer** on reminder and verify timer starts automatically when reminder fires.
- [ ] **Separate Custom Templates:** Confirm editing Reminder custom message (`+ Name`, `+ Streak`, `+ Block`, `+ Skip Nudge`) does not overwrite Completion or App-Block pop-up messages.
---

## 7. App Shield & Web / Adult DNS Shield
- [ ] **App Blocker (`RELAXED` & `STRICT`):** Block an app (Social, Games, Short Video, or Other) and open it → confirm `BlockedAppActivity` appears with your bold personalized nudge and **Focus on \<task\> →** button.
- [ ] **3-Second Emergency Bypass:** Hold bypass button for 3 seconds and verify temporary bypass works and logs to Shield → **Bypass**.
- [ ] **Web & Adult Shield (CleanBrowsing DNS):**
  - [ ] Turn ON Web & Adult Shield and confirm VPN notification shows **KoorVaal**.
  - [ ] Visit a known adult domain or `.xxx` / adult subdomain in Chrome → confirm it is blocked, `BlockedAppActivity` appears in browser, and root domain + subdomains are cached encrypted (`adult_dns_cache.enc`) for instant local blocking.
  - [ ] Open non-browser apps (e.g., WhatsApp, YouTube) → confirm background tracker DNS blocks do **not** trigger false full-screen "Site Protected" pop-ups.
- [ ] **Custom Block & Allowlist:** Open **Custom Block & Allowlist** card on DNS Shield, authenticate, add a private blocked site / allowlist exception, and verify **Test a Domain** reflects it.
- [ ] **Other VPN Coexistence:** When another VPN is active, confirm Shield explains Android's single-VPN limit and offers **Copy DNS Host** (`adult-filter-dns.cleanbrowsing.org`) + **Private DNS Settings** shortcut.
- [ ] **Screen Time Analytics (Shield → Screen Time):** Open Shield → **Screen Time** and verify the glassmorphic emerald hero card, interactive **5-Day Trend** bar chart (tap any day), **Peak Day / Top App** tiles, **Usage by Medium** formatted durations, and **Apps Breakdown** inline usage bars.
---

## 8. Share Studio & 30s Video Trimmer
- [ ] **Today & 7-Day Reports:** Toggle **Today** and **7 Days**; verify Time Blocks & Sessions, Tasks, and Activities are selectable and all selected items render on the 1080×1350 card.
- [ ] **Photo Background:** Pick a photo and verify crisp scrim + text readability.
- [ ] **WhatsApp-Style 30s Video Trimmer:**
  - [ ] Pick a video > 30s → confirm filmstrip thumbnails load, `RangeSlider` caps selection at ≤ 30s, dragging start seeks preview live, and **ALL LOGS — Scroll** overlay scrolls cleanly when > 4 items exist.
  - [ ] Test **Mute Original Audio** and **Add External Audio**, export, and share via WhatsApp/Instagram.
---

## 9. History & Sleep Quality
- [ ] **Daily / Weekly / Monthly Review:** Switch tabs and verify Deep, Shallow, Sleep, Attended Blocks, and Activity Logs totals.
- [ ] **Sleep Quality Rating:** End a Sleep block (or trigger Sleep prompt), rate **1★–5★** + optional note, save, and verify average Sleep Quality (`★ X.X`) displays in History Review.
- [ ] **Accountability & Delete Confirmation:** Verify recent skipped blocks + reasons appear in History, and deleting a session shows full details before confirming.
