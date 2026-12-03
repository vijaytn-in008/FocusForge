# KoorVaal — Free, Local-First Focus, App Blocker & Adult Site Shield for Android

**KoorVaal** is an open-source, privacy-first Android productivity and digital discipline app. Built for students, engineers, and anyone serious about reclaiming their attention, KoorVaal combines **App Blocking**, **On-Device Adult & Distraction DNS Filtering**, **Multi-Cycle Pomodoro & Focus Timers**, **Time Blocking**, **Habit & Streak Tracking**, **Sleep Quality Logging**, and **WhatsApp/Instagram-Ready Focus Reports** — 100% free, offline-capable, with zero ads, zero accounts, and zero cloud tracking.

---

## Key Features

### 1. App Shield & Focus Modes
- **Relaxed & Strict Profiles:** Block distracting apps (Social Media, Games, Short Video, or any installed app) on-demand or automatically during scheduled Time Blocks.
- **Instant Focus Diversion:** Opening a blocked app shows a personalized focus nudge and takes you straight back to your active task or timer (with a 3-second hold Emergency Bypass when genuinely needed).
- **Screen Time & Attempt Insights:** Track daily app usage and blocked-open attempts locally.

### 2. Web & Adult Site Shield (Local DNS VPN)
- **CleanBrowsing Adult Filter + On-Device Classifier:** Routes DNS lookups locally through `adult-filter-dns.cleanbrowsing.org` (`185.228.168.168`) combined with on-device adult domain heuristics and **Android Keystore AES-256-GCM encrypted caching** that blocks root domains and all subdomains (`*.domain.tld`).
- **Custom Blocklist & Allowlist:** Protected by device biometrics/PIN with `FLAG_SECURE`.
- **VPN Coexistence Guidance:** Clear Private DNS (`adult-filter-dns.cleanbrowsing.org`) option for users already running another VPN.

### 3. Multi-Cycle Pomodoro & Focus Timer
- **Customizable Intervals:** Set hours, minutes, or seconds; configure Pomodoro Focus + Break durations, number of Focus Sessions (`1–12`), and number of Breaks.
- **Persistent Foreground Service:** Accurate countdown even with screen off, plus custom sound/music or vibration alerts.
- **Duolingo-Style Streak Celebration:** Animated streak counter and 7-day weekly window (`M T W T F S S`) after completing sessions.

### 4. Smart Schedule: Time Blocks, Tasks & Activities
- **Unified Time Blocking:** Schedule Deep Work, Shallow Work, Breaks, Sleep, or Custom Categories (with emoji, optional Place, overlap toggle, and specific-date or recurring days).
- **Tasks & Activities:** Track daily/weekly/monthly habit goals with one-tap universal units (`min`, `times`, `pages`, `chapters`, `topics`, `meters`, `litres`), Yesterday's daily progress, and Weekly/Monthly goal reviews.
- **Honest Accountability:** Explicit block-start tracking, mandatory valid reasons when skipping blocks, and Sleep Quality (`1–5★`) tracking.

### 5. Share Studio & 30-Second Video Trimmer
- **Daily & 7-Day Focus Reports:** Generate `1080×1350` report cards with your name, streak, completed time blocks, tasks, activities, and custom background photos.
- **WhatsApp-Style 30s Video Trimmer:** Trim any video up to 30 seconds with a thumbnail filmstrip scrubber, mute/replace audio, and overlay your scrollable focus report.

### 6. Portable JSON Backup & Restore
- Export and restore all Time Blocks, Tasks, Activities, Sessions, Block Runs, Custom Categories, and Profile Name in one tap (`koorvaal-backup.json`).

---

## Distribution Flavors

- **`KoorVaal-standard.apk`** *(Recommended / Minimal Permissions)*: Silences notifications during focus blocks via **Do Not Disturb** (`ACCESS_NOTIFICATION_POLICY`) without `BIND_NOTIFICATION_LISTENER_SERVICE`.
- **`KoorVaal-full.apk`**: Includes `NotificationListenerService` to dismiss notifications from blocked apps during active focus blocks.

---

## Build & Verify

```bash
./gradlew testStandardDebugUnitTest assembleStandardRelease --max-workers=2 --no-daemon -Dorg.gradle.jvmargs="-Xmx3072m"
```

---

## License

**KoorVaal** is free software licensed under the **GNU General Public License v3.0 (GPLv3)**. See [LICENSE](file:///home/vijay/Documents/Projects/FocusForge/LICENSE) for details.
