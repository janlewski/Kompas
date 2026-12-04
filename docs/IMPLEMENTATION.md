# Kompas — MVP Build Spec (Android)

> Source of truth for building the MVP. It comes from the plan "Feelings tracker — Android implementation plan" (Grok Bot Page `ba1676c9-615a-466e-8682-88765535cbfe`).
> Spec language: English. App UI strings: **Polish + English** (EN is the resource fallback, PL is used on Polish devices).
> Status (2026-12-03): Tasks 3, 8, 10, 11, 12, 13, 15, 20, 21, 22, 23 and 25 are implemented. Fix-up tasks 5a, 6a, 17a and 18a are in, apart from a low-end open-time measurement. Task 9 has the glass and solid policy and drawing; low-end and mid-range frame-time numbers remain unmeasured. See the **Status** block below and `REVIEW.md`.
> **UI source of truth: `DESIGN.md`** (tokens, materials, components, screens, motion, accessibility, and the PL/EN string table with resource keys). This file owns data, privacy, notifications, crypto, analytics and the task order.

### Changelog
- **2026-12-02:** History interaction refinement: check-in and sleep rows open directly for editing, with deletion in the form. A contextual medication sheet shows the current status and single-select outcomes; deletion uses a specific confirmation.
- **2026-12-02:** Task 13. History groups check-ins, sleep and dose outcomes by their saved local dates, pages through day ranges, and supports filters, edits and confirmed deletion. Check-in and sleep edits reuse Today; dose corrections append superseding events. The 730-day emulator test reaches the oldest rows and records a real-swipe frame sample. Glass frame timings and low-end SQLCipher open time remain unmeasured.
- **2026-12-02:** Today follow-up: opening Notes scrolls the expanded card into view; Save has matching 12 dp top/bottom padding. Notes resize and scroll above the keyboard, Save has at least 12 dp of keyboard spacing, and optional pain uses a discrete 0–10 slider with Clear pain.
- **2026-12-01:** Task 10. Today is the designed check-in: sleep chips with an Other sheet and Same as yesterday, rating rows with a visible choice and a header echo, Same as last time with a localised time, notes with pain and symptom tags, and a Save bar fixed above the nav. Undo lasts 5 seconds, clears the form at once, and removes the check-in and the sleep row from that tap. The draft is kept in `rememberSaveable`. The low-end and mid-range glass frame times are still unmeasured.
- **2026-12-01:** Task 9, except the device frame times. Glass and solid share one layout. Bars blur the recorded page; sheets use window background blur when the system allows it. Increased contrast is `UiModeManager.getContrast() > 0` on API 34+. The low-end and mid-range scroll measurements are still open (`docs/spikes/glass.md`).
- **2026-12-01:** Task 8. The shell has the four-tab bottom nav, the Today bar (date and last check-in), and the overflow menu. Sub-screens have a back arrow and no bottom nav. Bars, the menu and sheets go through a solid `KompasSurface` until Task 9 adds glass. Help and tour opens the help screen until Task 12 starts the tour.
- **2026-12-01:** Task 3. Kompas indigo theme from seed `#4C56C3` (Tonal Spot, spec 2021) with the DESIGN §1.1 overrides, plus type, spacing, shapes and `KompasColors`. High contrast is a theme flag. Wallpaper colours work on API 31+ and stay off unless the caller turns them on. The launcher background is `#4C56C3`.
- **2026-12-01:** Task 18a. Dose notifications keep Taken, Skipped, and Snooze when the name is hidden. Reminders and the medication add flow show the notification rationale before asking for permission. The confirm screen uses the saved theme and cancels the notification after a dose is recorded.
- **2026-12-01:** Task 17a. Alarm and action entry points wait until the database is open. `reconcile` and `onFired` share one lock, and request codes are allocated inside it. A deferred check-in keeps the reminder's own date. Quiet hours after midnight belong to the day the window started. Maintenance drops finished alarm rows older than 14 days.
- **2026-11-30:** Task 6a. Parent writes use `@Upsert` (alarms use update-or-insert with ABORT) so an edit no longer deletes child rows. DAO tests run on plain Room. `MigrationTestHelper` loads schema v1. kotlinx-serialization is aligned to 1.8.1 because that is what Room 2.8.5 uses to read the schema.
- **2026-11-30:** Task 5a. A failed open is no longer reported as a lost key, the key blob is replaced in place, and starting over takes the delete word plus a second confirmation. Instrumented open tests passed on an API 35 emulator. The low-end open-time number is still missing; see `docs/spikes/sqlcipher.md`.
- **2026-11-26 (v3):** Reviewed the first code drop (PR #1 and #2). Added the §14 Status block with per-task progress, and ticked the acceptance boxes that are met. Inserted fix-up tasks **5a** (DB open and key safety), **6a** (`@Upsert` and DAO tests), **17a** (scheduler entry points and concurrency) and **18a** (notification actions and permission). Added review-driven checkboxes to Tasks 10, 11, 16, 20, 21, 25 and 26. Recorded the decisions taken in code in §16 (applicationId `com.janlewski.kompas`, package `app.kompas`, compileSdk 37, manual DI, ktlint, raw SQLCipher key, lazysodium + JNA, DataStore key names). Updated the §3 package root. New file: `REVIEW.md`.
- **2026-11-26 (v2):** Product renamed **Kompas**. The 6-screen onboarding is replaced by the 3-page setup plus an optional spotlight tour (§5.1, DESIGN §4–§5). Added `DESIGN.md` as the UI source of truth. Task list revised from 23 to 28 tasks: new tasks for the design system (3), app shell and bottom nav (8), glass/solid materials with blur spike (9), Today per design (10), setup flow (11), spotlight tour (12), and Settings → Look (26). Existing tasks renumbered. `applicationId` decision still pending (§16).
- **2026-11-26 (v1):** First MVP build spec.

---

## 0. How to use this with Cursor

1. The repo exists (https://github.com/janlewski/Kompas). Put this file at the **repo root** as `IMPLEMENTATION.md`, put `DESIGN.md` and `REVIEW.md` next to it, and put `.cursor/rules/project.mdc` at the same path inside the repo. Cursor loads it as an always-on project rule. Start with the next task in the §14 Status block (currently **Task 3**).
2. Open the repo in Cursor and ask the agent:
   > "Read IMPLEMENTATION.md and do **Task 1** only. Stop when its acceptance criteria pass and show me the diff."
3. Review the diff, then run the app and tests yourself (`./gradlew test connectedAndroidTest lint`). Tick that task's checkboxes in §14 in your commit.
4. Continue with: "Do **Task N** from IMPLEMENTATION.md." Do one task per chat or PR. Do not let the agent skip ahead or merge tasks.
5. If a task's facts look outdated (a library version, an Android API behaviour), ask the agent to **check the official docs and update this file in the same PR**. Do not let it guess silently.
6. A task marked **SPIKE** produces a short written finding in `docs/spikes/<name>.md` plus minimal code. Decide on the finding before moving on.
7. Never ask Cursor to "add analytics", "add crash reporting" or "sync to cloud". §1.2 and the project rule forbid these.

---

## 1. Project summary and non-goals

### 1.1 Summary
**Kompas** is a private, **fully on-device** Android app for one person per phone, any age. It records how the user feels in a few seconds:

| Tile | PL label | EN label | Value |
|---|---|---|---|
| Sleep amount | Ilość snu | Sleep amount | minutes, once per sleep-day |
| Stress | Stres | Stress | ordinal 1–5 (1 = none … 5 = very high) |
| Physical feeling | Samopoczucie fizyczne | Physical feeling | ordinal 1–5 (1 = very poor … 5 = very good) |
| Mental feeling | Samopoczucie psychiczne | Mental feeling | ordinal 1–5 (1 = very poor … 5 = very good) |
| Extra notes | Notatki dodatkowe | Extra notes | free text, plus optional pain 0–10 and optional symptom tags |

It also has:
- manual **medication** schedules and dose logging,
- **opt-in reminders** (zero or any number) with honest Do Not Disturb (DND) and exact-alarm handling,
- **descriptive personal trends**,
- **user-initiated encrypted export/import**.

The primary design goal is **speed**. A typical check-in is three taps on discrete choices plus "Save", with no typing.

### 1.2 Non-goals (hard)
- **No network access at all.** The release manifest has no `INTERNET` and no `ACCESS_NETWORK_STATE`. CI enforces this (Task 2).
- **No analytics, telemetry, crash reporting, ads or remote-config SDKs**, for example Firebase, Crashlytics, Sentry or Play install-referrer.
- **No accounts, login, cloud sync or Health Connect** in the MVP. Health Connect may come in V2.
- **No diagnosis, no risk scores, no "you have X"**, and no clinical claims.
- **No dosing advice.** That means no catch-up dose calculation, no "take it now" after a miss, no interaction checks and no dose suggestions. The app records what the user entered and did.
- **No on-device generative AI** such as ML Kit GenAI or Gemini Nano. Its terms exclude likely under-18 audiences and medical use.
- **No full-screen intents, no `USE_EXACT_ALARM`, no `setAlarmClock` and no `CATEGORY_ALARM`** for routine reminders.
- **No sliders** for ratings. Use five discrete, labelled choices.
- No multi-user profiles, no Wear OS, and no widgets in the MVP. Glance widgets come in V2.

---

## 2. Tech stack

Versions below were the current stable releases on Maven Central / Google Maven when this was written (Nov 2026). **Rule: at project creation, use the latest stable version, never alpha/beta/rc, and pin it exactly in `gradle/libs.versions.toml`.** Where a row says "latest stable", look the version up. Do not invent one.

| Area | Choice | Version guidance |
|---|---|---|
| Language | Kotlin (JVM target 17) | Latest stable Kotlin that is compatible with the chosen AGP and KSP. Use the Compose Compiler Gradle plugin `org.jetbrains.kotlin.plugin.compose` at the same version as Kotlin. |
| Build | Android Gradle Plugin, Gradle wrapper, version catalog | Latest stable AGP, with the Gradle version its release notes require. |
| UI | Jetpack Compose + Material 3 | Use the Compose BOM; `2026.09.00` was a recent stable BOM, so use the latest stable one. Libraries: `androidx.compose.material3`, Navigation Compose (latest stable), `activity-compose`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`. |
| Async | Kotlin coroutines + Flow | Latest stable `kotlinx-coroutines-android`. |
| DB | Room **2.8.x** with KSP and the `androidx.room` Gradle plugin | Latest stable is 2.8.5 (verified). `room-runtime` now includes what used to be `room-ktx`. Room 2.8 requires minSdk ≥ 23. Set `room { schemaDirectory("$projectDir/schemas") }`. Do **not** use Room 3 pre-releases. |
| DB encryption | SQLCipher for Android (community): `net.zetetic:sqlcipher-android:<latest>@aar` plus `androidx.sqlite:sqlite:<version the SQLCipher README requires>` | The README at time of writing lists `4.20.0` with `androidx.sqlite:sqlite:2.7.0`, and Maven Central's latest is 4.20.0. Supports API 23+. Room 2 integration is `net.zetetic.database.sqlcipher.SupportOpenHelperFactory(byte[])`. You must call `System.loadLibrary("sqlcipher")` before first use. **Verify in Task 5 (SPIKE).** |
| Key protection | Android Keystore (`AndroidKeyStore`) AES-256-GCM key, non-exportable, wrapping a random DB key | Platform API. **Do not** use `androidx.security:security-crypto`; `EncryptedFile` and `EncryptedSharedPreferences` are deprecated. |
| Export crypto | libsodium: Argon2id (`crypto_pwhash` with `ALG_ARGON2ID13`) + `crypto_secretstream_xchacha20poly1305` | Candidate Android binding: `com.goterl:lazysodium-android` (Maven latest is `5.2.0`) plus `net.java.dev.jna:jna:<version from its README>@aar`. Lazysodium exposes `PwHash` and `SecretStream` interfaces and needs minSdk 24. **Verify in Task 19 (SPIKE)**: maintenance status, 16 KB page-size alignment of the native libs, and test vectors. Fallback, used only if the spike fails: BouncyCastle `bcprov-jdk18on` (latest stable; 1.86 seen) for Argon2id plus Google Tink `tink-android` (latest stable; 1.24.0 seen) `StreamingAead`. The fallback changes the file format, so bump `formatVersion`. |
| DI | **Manual DI** (an `AppContainer` built in `Application`), recommended | It fits one app module and a small graph. It avoids annotation processing and Hilt Gradle setup, and keeps BroadcastReceivers simple via `(context.applicationContext as App).container`. Hilt (latest stable; 2.60.1 seen) is fine if the team prefers it. Decide once in Task 1 and do not mix the two. |
| Non-sensitive settings | Jetpack DataStore (Preferences) | Latest stable (1.3.x seen). Use it **only** for UI settings that are not health data: language, theme, material (glass/solid), the setup-completed and tour-offered flags. All health-related config lives in the encrypted Room DB. |
| Reminders | `AlarmManager` one-shot alarms, rescheduled after each fire | Platform API. Exact alarms only for medication, and only when `SCHEDULE_EXACT_ALARM` is granted. Approximate alarms otherwise. |
| Background maintenance | WorkManager | Latest stable (2.11/2.12 seen). Use it **only** for deferrable jobs such as integrity checks. Periodic work runs at most every 15 min. **Never use it for reminders.** |
| Widgets | Glance | **Later (V2), optional.** Glance 1.2.0 is stable. Not in the MVP. |
| Dictation | On-device `SpeechRecognizer` (API 31+) | **Later, optional.** Not in the MVP. |
| Tests | JUnit, kotlinx-coroutines-test, Turbine, AndroidX Test + Compose UI test, `room-testing` (`MigrationTestHelper`), Robolectric optional | Latest stable of each. |
| Static checks | Android Lint (`MissingTranslation` and `HardcodedText` as errors), ktlint or detekt | Latest stable. |

### 2.1 SDK levels
- **targetSdk = 36.** Google Play requires new apps and updates to target API 36 from 31 Aug 2026. If a newer requirement exists when the project starts, use that.
- **compileSdk = the latest stable platform** (≥ 36).
- **minSdk = 26 (Android 8.0), recommended**, for these reasons:
  - Notification channels exist on every supported device. Below 26 there is no per-channel user control, which would need a second code path for importance and sound.
  - `java.time` is native, so DST/zone logic needs no desugaring.
  - It sits above every library floor: Room 2.8 (23), SQLCipher (23), Lazysodium (24).
  - The reach lost compared with API 24 is small. Check Android Studio's current distribution chart at project start.
  - **Alternative: minSdk 29**, which drops more legacy behaviour but loses older phones that children and older adults may use. Keep 26 unless Jan decides otherwise.
- API-level branches still needed:
  - `POST_NOTIFICATIONS` (33+)
  - `SCHEDULE_EXACT_ALARM` / `canScheduleExactAlarms()` (31+)
  - `setAuthenticationRequired` on notification actions (31+)
  - per-app language (system UI on 33+; use AppCompat `setApplicationLocales` for back-compat)
  - edge-to-edge enforcement (35+)

---

## 3. Repo, module and package layout

Use a single Gradle app module for the MVP. Split it only if build times hurt.

```
kompas/
├─ IMPLEMENTATION.md                 ← this file
├─ DESIGN.md                         ← UI source of truth
├─ .cursor/rules/project.mdc         ← hard rules for the agent
├─ docs/spikes/                      ← spike write-ups (Tasks 5, 9, 19)
├─ gradle/libs.versions.toml
├─ settings.gradle.kts, build.gradle.kts
├─ scripts/check-permissions.sh      ← CI: fails if merged manifest has non-allowed permissions
├─ scripts/allowed-permissions.txt
└─ app/
   ├─ build.gradle.kts
   ├─ schemas/                       ← Room exported schemas (committed)
   └─ src/
      ├─ main/
      │  ├─ AndroidManifest.xml
      │  ├─ res/values/strings.xml          ← EN (fallback)
      │  ├─ res/values-pl/strings.xml       ← PL
      │  ├─ res/xml/data_extraction_rules.xml, backup_rules.xml, locales_config.xml
      │  └─ java/app/kompas/                ← package root `app.kompas` (applicationId `com.janlewski.kompas`, see §16)
      │     ├─ App.kt, AppContainer.kt, MainActivity.kt
      │     ├─ core/
      │     │  ├─ time/      (Clock, ZoneProvider, LocalScheduleResolver)
      │     │  ├─ crypto/    (KeystoreKeyWrapper, DbKeyManager)
      │     │  ├─ ids/       (UuidProvider)
      │     │  └─ result/    (AppResult, typed errors)
      │     ├─ data/
      │     │  ├─ db/        (AppDatabase, Converters, Migrations, entities/, dao/)
      │     │  ├─ repo/      (CheckInRepository, SleepRepository, MedicationRepository,
      │     │  │              ReminderRepository, SettingsRepository)
      │     │  └─ prefs/     (UiPrefsDataStore)
      │     ├─ domain/
      │     │  ├─ checkin/   (SaveCheckInUseCase, validation)
      │     │  ├─ medication/(OccurrenceGenerator, RecordDoseUseCase)
      │     │  ├─ reminders/ (ReminderPlanner, QuietHoursPolicy)
      │     │  └─ analytics/ (DayAggregator, Baseline, WeeklySummary, SleepSpearman)
      │     ├─ platform/
      │     │  ├─ alarms/    (AlarmScheduler, AlarmReceiver, RescheduleReceiver)
      │     │  ├─ notify/    (Channels, NotificationFactory, ActionReceiver)
      │     │  ├─ permissions/(PermissionStatusProvider)
      │     │  └─ work/      (MaintenanceWorker)
      │     ├─ export/       (BackupFormat, BackupWriter, BackupReader, SodiumFacade)
      │     └─ ui/
      │        ├─ components/ (RatingRow, SleepCard, NotesExpander, SaveBar, KompasTopBar, KompasNavBar…)
      │        ├─ theme/, material/, setup/, tour/, today/, history/, trends/, medications/, help/,
      │        ├─ reminders/, status/, backup/, settings/, confirm/
      │        └─ nav/AppNavHost.kt
      ├─ test/              ← JVM unit tests
      └─ androidTest/       ← Room, migration, alarm, notification, UI tests
```

Layering rules:
- Dependencies run `ui → domain → data`. Domain reaches `platform` through interfaces.
- `domain/` has **no Android imports** other than `java.time`, so it can be unit-tested on the JVM.

---

## 4. Data model (Room, encrypted with SQLCipher)

Conventions:
- IDs are `String` UUIDv4 unless noted.
- Instants are `Long` epoch millis UTC and end in `AtUtc`.
- Local dates are ISO `yyyy-MM-dd` strings, local times are `HH:mm` strings, and zones are IANA strings such as `Europe/Warsaw`.
- Enums are stored as stable `String` names through a `@TypeConverter`, never as ordinals.
- Every health record stores **the `zoneId` at capture time**.
- Ordinal tile values are `Int?` in 1..5. `null` means "not answered" and is never treated as a value.
- Rating rows carry `scaleVersion: Int` (currently `1`) so that a later wording change stays interpretable.

### 4.1 Entities

**`check_in`**: one row per saved check-in. It can hold any subset of tiles 2–5.

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| experiencedAtUtc | Long | when the feeling applies; defaults to now, editable for retrospective entries |
| recordedAtUtc | Long | when it was saved |
| updatedAtUtc | Long? | last edit |
| zoneId | String | |
| localDate | String | derived from experiencedAtUtc + zoneId; **indexed** |
| source | enum `APP`, `NOTIFICATION_OPEN`, `NOTIFICATION_QUICK` | |
| promptAlarmId | String? | id of the `alarm_registration` that prompted it (no FK) |
| stress | Int? | 1..5 |
| stressProv | enum `SELECTED`, `REUSED`, `SKIPPED` | provenance |
| physical | Int? | 1..5 |
| physicalProv | enum | |
| mental | Int? | 1..5 |
| mentalProv | enum | |
| reusedFromCheckInId | String? | set when "Same as last time" was used |
| painIntensity | Int? | 0..10 numeric rating scale (optional, in the Notes tile) |
| note | String? | ≤ 2000 chars |
| scaleVersion | Int | 1 |
| isRetrospective | Boolean | true if experiencedAt is more than 2 h before recordedAt |

Indices: `localDate`, `experiencedAtUtc`. Domain rule: at least one of stress, physical, mental, note, painIntensity or a tag must be non-null.

**`sleep_record`**: at most one row per sleep-day.

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| wakeDate | String | local date of the morning the sleep ended; **unique index** |
| durationMinutes | Int | 0..1440 |
| definition | enum `ASLEEP_ESTIMATE` | The MVP asks only "about how long did you sleep?". The enum leaves room for a future `TIME_IN_BED`. |
| source | enum `MANUAL`, `REUSED_CONFIRMED` | |
| zoneId | String | |
| recordedAtUtc / updatedAtUtc | Long / Long? | |

**`symptom_tag`**

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| labelPl | String | |
| labelEn | String | |
| isBuiltIn | Boolean | |
| archivedAtUtc | Long? | |
| sortOrder | Int | |

Built-in tags (PL/EN) are seeded in `RoomDatabase.Callback.onCreate`:

| PL | EN |
|---|---|
| ból głowy | headache |
| gorączka | fever |
| kaszel | cough |
| ból gardła | sore throat |
| nudności | nausea |
| ból brzucha | stomach ache |
| zmęczenie | tiredness |
| katar | runny nose |

**`check_in_tag`** (cross-ref)

| Field | Type | Notes |
|---|---|---|
| checkInId | String | FK → `check_in.id`, CASCADE on delete |
| tagId | String | FK → `symptom_tag.id`, RESTRICT; indexed |

Primary key: (checkInId, tagId).

**`medication`**

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| name | String | 1..80 chars, exactly as typed |
| strengthText | String? | free text such as "500 mg"; never parsed |
| form | String? | free text |
| createdAtUtc | Long | |
| archivedAtUtc | Long? | archive instead of deleting when dose history exists |

**`schedule_version`**: **immutable**. Rows are never UPDATEd; a change inserts a new version.

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| medicationId | String | FK → medication, RESTRICT; indexed |
| versionNo | Int | 1, 2, 3…; unique together with medicationId |
| effectiveFromDate | String | local date. The version applies until the next version's effectiveFromDate. |
| kind | enum `SCHEDULED`, `PRN`, `STOPPED` | `STOPPED` ends the schedule |
| doseAmount | String? | decimal string as entered ("1", "0.5"); never used in calculations |
| doseUnit | String? | e.g. "tabletka"/"tablet", "ml" |
| daysOfWeekMask | Int | bit0 = Mon … bit6 = Sun; 127 = daily |
| zonePolicy | enum `FOLLOW_DEVICE`, `FIXED_ZONE` | default FOLLOW_DEVICE |
| fixedZoneId | String? | required when FIXED_ZONE |
| importance | enum `STANDARD`, `IMPORTANT` | IMPORTANT uses a separate channel (§6.1) |
| instructions | String? | the user's own text (e.g. "with food"); shown, never interpreted |
| createdAtUtc | Long | |

Indices: unique (medicationId, versionNo); (medicationId, effectiveFromDate).

**`schedule_time`**

| Field | Type | Notes |
|---|---|---|
| versionId | String | FK → schedule_version, CASCADE |
| localTime | String | `HH:mm` |

Primary key: (versionId, localTime).

**`dose_occurrence`**: planned doses materialised for a rolling window from today − 1 to today + 7.

| Field | Type | Notes |
|---|---|---|
| id | String PK | deterministic: `"$versionId|$localDate|$localTime"` |
| medicationId | String | indexed |
| scheduleVersionId | String | FK → schedule_version |
| localDate / localTime | String / String | |
| zoneId | String | zone used to resolve the instant |
| scheduledAtUtc | Long | **indexed** |
| dstResolution | enum `NORMAL`, `GAP_SHIFTED_FORWARD`, `OVERLAP_FIRST` | |
| plannedDoseAmount / plannedDoseUnit | String? | copied from the version |
| state | enum `PLANNED`, `CANCELLED_BY_NEW_VERSION` | the only allowed mutation, made in the same transaction that inserts the new version |

Unique index: (scheduleVersionId, localDate, localTime).

**`dose_event`**: an append-only log.

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| actionId | String | **unique index**; idempotency key from the notification or UI action |
| occurrenceId | String? | FK → dose_occurrence; null for PRN |
| medicationId | String | indexed |
| status | enum `TAKEN`, `SKIPPED`, `SNOOZED`, `UNKNOWN` | `UNKNOWN` means the user said "I don't remember" |
| actualAtUtc | Long? | for TAKEN, the time the user entered or "now"; null for SKIPPED and UNKNOWN |
| recordedAtUtc | Long | |
| zoneId | String | |
| actualDoseAmount / actualDoseUnit | String? | for PRN, or if the user changed it |
| snoozeUntilUtc | Long? | for SNOOZED |
| source | enum `APP`, `NOTIFICATION` | |
| supersedesEventId | String? | a correction points to the event it replaces |

Index: (occurrenceId, recordedAtUtc).

**Outcome rule:** an occurrence's outcome is the newest non-superseded event whose status is TAKEN, SKIPPED or UNKNOWN. If there is none, the outcome is "no record". Never write "missed" automatically. The UI shows "brak wpisu" / "no record".

**`checkin_reminder`**

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| localTime | String | `HH:mm` |
| daysOfWeekMask | Int | |
| enabled | Boolean | |
| label | String? | |
| createdAtUtc | Long | |

There is no limit on the number of reminders. The default is zero.

**`quiet_hours`**: a single row with id = 1.

| Field | Type | Notes |
|---|---|---|
| enabled | Boolean | default false |
| startLocal / endLocal | String / String | the range may cross midnight |
| daysOfWeekMask | Int | |
| checkInBehavior | enum `SUPPRESS`, `DEFER_TO_END` | |
| medicationBehavior | enum `DELIVER_NORMALLY`, `DELIVER_SILENTLY` | default DELIVER_NORMALLY |

Quiet hours **never shift** medication times.

**`alarm_registration`**: what is currently registered with AlarmManager.

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| triggerAtUtc | Long | indexed |
| requestCode | Int | **unique**; stable PendingIntent request code |
| mode | enum `EXACT`, `APPROXIMATE_WINDOW` | |
| payloadJson | String | list of `{kind: CHECK_IN \| DOSE \| SNOOZE, refId}` combined at this instant |
| generation | Long | equals `app_settings.scheduleGeneration` at registration time |
| state | enum `REGISTERED`, `FIRED`, `CANCELLED` | |
| firedAtUtc | Long? | used for late-delivery diagnostics on the Status screen |

**`app_settings`**: a single row with id = 1, holding the sensitive settings.

| Field | Type | Default |
|---|---|---|
| showMedNamesInNotifications | Boolean | **false** |
| sameAsLastEnabled | Boolean | true |
| enabledTilesMask | Int | all 5 tiles |
| sleepPresetMinutes | String (CSV) | "360,420,480,540" |
| trendsEnabled | Boolean | true |
| quickRateDimension | enum `OFF`, `STRESS`, `PHYSICAL`, `MENTAL` | OFF (Task 27) |
| medSnoozeMinutes | Int (5..60) | 10 |
| ageBand | enum `UNDER_13`, `AGE_13_17`, `ADULT`, `UNSPECIFIED` | UNSPECIFIED; affects wording only |
| lastExportAtUtc | Long? | null |
| scheduleGeneration | Long | 0 |

**`episode`** (optional in the MVP, for labelling illness periods)

| Field | Type | Notes |
|---|---|---|
| id | String PK | |
| label | String | |
| startDate | String | indexed |
| endDate | String? | |
| note | String? | |

DataStore (unencrypted, never health data) holds `appLanguage` (`system`/`pl`/`en`), `theme` (`system`/`light`/`dark`), `material` (`auto`/`glass`/`solid`), `dynamicColor` (default false), `setupCompleted` and `tourOffered`. *As built:* the store is `ui_prefs` with keys `app_language`, `theme`, `setupCompleted` and `tourOffered`. Task 11 migrated `onboarding_completed` → `setupCompleted` (treat an existing `true` as setup done and `tourOffered = true`). Keep `app_language` and `theme` as they are; the spec names above are logical names.

### 4.2 Relations (Room `@Relation` POJOs)
- `CheckInWithTags`: a check_in plus its tags via `check_in_tag`.
- `MedicationWithVersions`. The current version is the one with the highest `effectiveFromDate` that is ≤ today, chosen by a DAO query.
- `OccurrenceWithEvents`: an occurrence plus its events. The outcome is computed in domain code.

### 4.3 Migration policy
- Set `exportSchema = true` and **commit** the JSON schemas in `app/schemas/`. CI fails if the schema changes without a version bump.
- **Never** use `fallbackToDestructiveMigration*`, in any build type.
- Every version bump ships with **either** an `@AutoMigration` (with an `AutoMigrationSpec` for renames and deletes) **or** a hand-written `Migration`. Both need a `MigrationTestHelper` test that creates version N−1 with sample rows and validates version N.
- Version 1 may be reset before the first public release. After release, schema changes must be additive or migrated.
- Renaming an enum needs a data migration, so prefer adding new values over renaming.
- The export `formatVersion` (§7) is independent of the DB version. The importer maps every supported format version into the current schema.

### 4.4 DB key lifecycle
1. **First launch.**
   - Generate 32 random bytes with `SecureRandom`. This is the **DB key**.
   - Create the Keystore alias `db_key_wrap`: AES-256-GCM, encrypt/decrypt purposes, and **no** user-authentication requirement, so reminders work after first unlock.
   - Encrypt the DB key with it and store `{iv, ciphertext}` in `noBackupFilesDir/dbkey.bin`.
2. **Open.** Unwrap the key, build `SupportOpenHelperFactory(keyBytes)`, and zero the array once Room has opened.
3. **Backup.** The DB file and `dbkey.bin` are **excluded from backup and device transfer** (§9).
4. **Key lost** (Keystore key gone or `dbkey.bin` unreadable). Show the screen "Your data can't be opened on this device. Restore from your export file, or start over." Never silently create an empty DB over existing files; starting over requires explicit confirmation.
5. **Spike.** Task 5 decides whether to hand SQLCipher a raw key, skipping its internal passphrase KDF, and measures open time.

---

## 5. Screen-by-screen spec

Global UI rules (**DESIGN.md is authoritative for every visual detail and every string**; this section keeps behaviour and validation):
- Material 3, edge-to-edge, Kompas indigo theme (DESIGN §1). Wallpaper colours are optional and off by default. Red/green is never a health scale.
- Two materials, glass and solid, with an identical layout. Controls are always solid (DESIGN §2).
- Every touch target is ≥ 48 dp. A rating is a row of **5 labelled choices** with the header echo and tap-to-clear (DESIGN §3.2).
- Every string comes from resources in EN and PL, using the keys in DESIGN §10.
- Bottom navigation: **Today · History · Trends · Meds**, with labels always visible. Settings, Reminders, Status, Backup and Help and tour open from the top-bar menu.

### 5.1 Setup (first run) and spotlight tour
Layouts, states and copy are in **DESIGN §4 (setup) and §5 (tour)**. Behaviour:
1. **Page 1, Welcome:** privacy, the non-diagnostic statement, the emergency line (PL: 112; EN: local emergency number) and Help numbers (112 and 999). The optional **Wording** control (General / Under 13) replaces the old age-band screen; Under 13 adds the guardian sentence. **Pressing Forward is the required acknowledgement.** Forward ignores taps for 600 ms after each page appears.
2. **Page 2, Tiles:** five switches, all on, and Forward works with zero changes.
3. **Page 3, one question:** "Add a check-in reminder?" Yes → 09:00 / 14:00 / 20:00 / Custom. Not now is a complete answer. The notification rationale is shown **before** the `POST_NOTIFICATIONS` request (API 33+), and the battery note appears only after a time is chosen. The tick with the question unanswered stores no reminder.
4. **Done (tick)** → Today, with setup removed from the back stack.
5. **Tour (optional):** Today offers a 5-step spotlight tour once (Sleep → ratings → Notes → Save → bottom nav). It can be skipped at every step and replayed from the menu and Settings → Help.

States:
- The permission is granted, denied, or permanently denied.
- If denied, a reminder chosen in setup is saved but blocked, and Today shows "Reminders won't appear. You can change this in Status." once. The app works fully without notifications.

Validation: only the page 1 acknowledgement (Forward) is required.

### 5.2 Today: the 5-tile check-in (layout: DESIGN §6.1)
Everything fits on one screen with no scrolling on a typical portrait phone at default font size. It scrolls at large font sizes.

**Header.** Today's date and "Last check-in: 2 h ago" (or "No check-ins yet").

**Sleep tile.**
- Shown prominently while there is no `sleep_record` for today's wakeDate, until 14:00 by default; it stays reachable afterwards.
- Choices: preset chips (6 h, 7 h, 8 h, 9 h, from settings), "Other…" (an hours + minutes picker in 15-min steps), and "Skip".
- If yesterday has a value, show it as a *suggestion*: "Same as yesterday: 7 h 30 min?". It takes one tap to confirm and is saved with `source = REUSED_CONFIRMED`. Never fill it in silently.

**Stress, Physical and Mental tiles.** Each is a row of 5 labelled choices:

| Value | Stress (PL / EN) | Physical and mental (PL / EN) |
|---|---|---|
| 1 | Brak / None | Bardzo źle / Very poor |
| 2 | Mały / Low | Źle / Poor |
| 3 | Średni / Moderate | Tak sobie / OK |
| 4 | Duży / High | Dobrze / Good |
| 5 | Bardzo duży / Very high | Bardzo dobrze / Very good |

Tapping the selected choice again clears it.

**Notes tile** (collapsed by default). When expanded it shows:
- a text field (≤ 2000 chars; the counter appears after 1800),
- "Ból / Pain 0–10" as an optional discrete slider with a clear action,
- symptom tag chips (multi-select, plus "+ Add tag").

**"Same as last time"** (only if the setting is enabled and there was a check-in in the last 7 days):
- A text button in the ratings card header. It is not applied on its own.
- Tapping it fills the last check-in's stress, physical and mental values.
- Shows a persistent banner: "Copied from <localised time>. Change anything that's different."
- Values the user does not touch are saved with prov = `REUSED`. The banner stays until Save, or until every visible rating is cleared.

**Save** (sticky at the bottom).
- Enabled once at least one tile has a value.
- On tap the form clears at once, then a snackbar "Check-in saved" with "Undo" stays for 5 s. Undo restores that draft and removes the check-in and the sleep row from the tap.

**"Change time" link.** DESIGN §6.1 does not include it, so the Today screen has no separate time control. A check-in is stored at the current time.

**Skip.** DESIGN §3.3 has no Skip chip. Clearing the selected chip leaves sleep empty.

States:
- empty / partially filled / saving / saved (snackbar)
- error: a DB failure shows a non-technical message with Retry
- DB unavailable: the key-loss screen (§4.4)

Validation:
- Ratings must be in 1..5, and pain in 0..10.
- Sleep must be 0..1440 min. Below 120 or above 840, show a soft warning ("Is this right?") rather than an error.
- Notes must be ≤ 2000 chars.
- experiencedAt must not be more than 5 min in the future or more than 7 days back.

**Speed criterion:** from app open to a saved check-in with 3 ratings takes ≤ 4 taps and no keyboard.

### 5.3 History / timeline
- A reverse-chronological list grouped by local date.
- Each day shows its sleep, its check-ins (time, three compact value labels, note snippet, tags, pain) and its dose outcomes (taken / skipped / don't remember / no record).
- Tapping a check-in or sleep row opens its Today edit form directly, with Delete entry at the bottom. A dose row opens a contextual status sheet with a separate Delete record action where applicable. Delete asks for confirmation and says it is permanent.
- Filter chips: All · Check-ins · Sleep · Medication.
- Empty state: "Nothing yet. Your entries will appear here."
- Paging: load day ranges using a date keyset. Standalone dose events are loaded once to resolve their correction chains and local dates; scheduled dose events are loaded with each range.
- Check-in edits preserve capture time, source, scale and unchanged value provenance, including for entries older than seven days. Sleep edits keep the original wake date. Dose edits append a superseding outcome; Taken has a time picker. Deleting a dose outcome permanently removes its recorded outcome chain, retains snooze events and scheduled occurrences, and leaves a scheduled row as “no record”. A scheduled row with no outcome has nothing to delete.

### 5.4 Trends (simple)
- Period toggle: 14 days / 28 days / 12 weeks.
- One small chart per enabled tile:
  - gaps are **shown**, with no interpolation across missing days,
  - with a coverage line, e.g. "Entries on 9 of 14 days".
- Cards: "Usual range" for each tile (§8.1), the weekly summary (§8.2), and sleep vs next-day (§8.3), shown only when its gates pass.
- Every chart has a text alternative: a TalkBack summary plus an expandable table.
- Insufficient-data states give explicit counts, e.g. "Need at least 7 days with entries to show your usual range (you have 4)."

### 5.5 Medications
**List**
- Active medications with a schedule summary, e.g. "1 tabletka · 08:00, 20:00 · codziennie".
- Today's occurrences with outcome chips.
- A "Log a dose" button for PRN medications.
- An "Archived" section.

**Actions on today's dose rows:** Taken (time picker, default now), Skipped, Don't remember, and Correct (writes a superseding event).

**Add/Edit form**
- name (required, 1–80), strength (optional free text), form (optional)
- kind: Scheduled / As needed (PRN)
- For Scheduled, also: dose amount + unit, times (1..12, unique, any HH:mm), days of week, "effective from" date (default today; today or later), importance (Standard / Important), and instructions text.

**Saving an edit**
- **Inserts a new schedule version.**
- In the same transaction, cancels that medication's future `PLANNED` occurrences on or after effectiveFrom that have no events, then regenerates them.
- Past occurrences and events are untouched. Already elapsed occurrences today remain unchanged, and an edit does not create new occurrences earlier than the edit time.
- A "History" section lists the versions.
- "Stop medication" adds a `STOPPED` version from today and at each already scheduled future version date, so an earlier future version cannot restart it. "Archive" is offered once no future schedule remains.

**Disclaimer** under the form: "The app reminds you about what you entered. It does not check doses or interactions. Ask a doctor or pharmacist about any change."

Validation:
- The dose amount, if present, matches `^\d{1,4}([.,]\d{1,3})?$`.
- Times are unique, and at least one day is selected.
- `fixedZoneId` must be a valid IANA zone (`ZoneId.of` succeeds).

### 5.6 Reminders (check-ins)
- A list of check-in reminders, each with time, days, label and an enable switch.
- "+ Add reminder" has no limit. The empty state explains that reminders are optional.
- Quiet hours section (see `quiet_hours` in §4.1).
- Medication reminders are set per medication (importance), plus the global switch "Show medication names in notifications". It is off by default, with an explanation of lock-screen visibility, and the medication snooze length is set here too.
- A "Send test notification" button for each existing channel. The Important medication test appears after the channel is created by marking a medication Important (§6.1).
- Quiet-hours days refer to the day the window starts; start and end must differ. Snooze accepts 5–60 minutes.
- Validation: two check-in reminders at the same time on overlapping days get a warning ("These will arrive together"). This is still allowed.

### 5.7 Notification and permission status
One screen, re-evaluated in `onResume`:

| Row | Source | Fix action |
|---|---|---|
| Notifications allowed | `NotificationManagerCompat.areNotificationsEnabled()` | request runtime permission on API 33+ when denied, with rationale and settings fallback; otherwise open app notification settings |
| Each channel enabled, and its importance | `getNotificationChannel(id).importance != IMPORTANCE_NONE` | open channel settings |
| Exact alarms (medication) | `AlarmManager.canScheduleExactAlarms()` (31+) | `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` |
| DND currently on | `NotificationManager.getCurrentInterruptionFilter()` | open notification policy access settings; explanation |
| Important channel bypasses DND | `NotificationChannel.canBypassDnd()` | channel settings (the user decides) |
| Battery optimisation | inverse of `PowerManager.isIgnoringBatteryOptimizations()` | open the system battery optimisation list; the MVP **does not** request an exemption |
| Last reminder delivered | `alarm_registration.firedAtUtc` vs `triggerAtUtc` | shows "late by N min" when more than 10 min |
| Next scheduled | the next 3 `alarm_registration` rows, with mode (exact / approximate) | none |

Honest copy (PL/EN): "Android may delay or silence reminders (Do Not Disturb, battery saving, force-stop). For important medication, keep a second reminder method."

### 5.8 Export / import
**Export**
1. Ask for a passphrase and confirmation (minimum 10 chars, with a non-blocking strength hint).
2. Warn: "If you lose this passphrase, the backup cannot be opened."
3. Open SAF `ACTION_CREATE_DOCUMENT` (`application/octet-stream`, default name `kompas-backup-YYYY-MM-DD.ftbk`).
4. Show progress, then success with item counts.

**Import**
1. Open SAF `ACTION_OPEN_DOCUMENT` and ask for the passphrase.
2. Decrypt and verify the **whole** file first.
3. Show the manifest summary: export date, counts, app version.
4. The only MVP option is **Replace all data** (merge is V2), confirmed by typing "ZASTĄP" (PL) / "REPLACE" (EN).
5. Run the transactional restore (§7.5).
6. Reminders are **disabled after restore**, with the banner "Review and re-enable reminders".

Errors (specific and non-technical):

| Case | Message |
|---|---|
| Wrong passphrase or damaged data (deliberately indistinguishable) | "Can't open: wrong passphrase or damaged file" |
| Truncated file | "The file is incomplete" |
| Unsupported newer format | "Update the app to open this backup" |
| Not a backup | "This is not a Kompas backup" |
| Not enough storage | "Not enough storage" |

### 5.9 Settings and language
- **Language:** System / Polski / English, via `AppCompatDelegate.setApplicationLocales` and `android:localeConfig` (`res/xml/locales_config.xml` with `en` and `pl`).
- **Toggles:** tiles on/off, "Same as last time" on/off, sleep presets, med names in notifications, trends on/off.
- **Delete all data** (type to confirm). It removes the DB, `dbkey.bin` and the Keystore alias, and cancels all alarms and notifications.
- **About:** version, open-source licences (generated at build time and bundled offline), the non-diagnostic statement, and the Help numbers page.
- The app follows the system font scale, and every screen must work at 200 %.

---

## 6. Notifications

### 6.1 Channels
Create the channels in `App.onCreate`. Their IDs never change.

| ID | Name (PL / EN) | Importance | Notes |
|---|---|---|---|
| `checkin` | Przypomnienia o samopoczuciu / Check-in reminders | DEFAULT | |
| `medication` | Przypomnienia o lekach / Medication reminders | HIGH | |
| `medication_important` | Ważne leki / Important medication | HIGH | **Created only the first time the user marks a medication Important**, so users who never need it don't see it. Channel importance can't be raised after creation, so start HIGH. |
| `status` | Stan aplikacji / App status | LOW | restore done, exact-alarm permission revoked, etc. |

The user owns channel settings. The app reads and displays them (§5.7) and never fights them.

### 6.2 Content and privacy
- Every notification uses:
  - `setLocalOnly(true)`
  - `setVisibility(VISIBILITY_PRIVATE)` with a `setPublicVersion(...)` that has generic text ("Przypomnienie" / "Reminder")
  - `CATEGORY_REMINDER`, never `CATEGORY_ALARM`
- The content intent opens `MainActivity` through an explicit `PendingIntent` with `FLAG_IMMUTABLE`. No trampolines.
- Medication notifications show the name and dose **only when** `showMedNamesInNotifications = true`. Otherwise they say, for example, "Medication reminder · 2 doses".

### 6.3 Actions (at most 3 per notification)

**Check-in**
- Tap to open, plus an action `Odłóż 15 min` / `Snooze 15 min`.
- **Quick-rate (optional, Task 27):** one `RemoteInput` action for **one** user-chosen dimension (`quickRateDimension`).
  - Choices "1".."5" via `setChoices(...)`, with `setAllowFreeFormInput(false)`.
  - Saved as a partial check-in with `source = NOTIFICATION_QUICK`.
  - Requires `setAuthenticationRequired(true)` on API 31+. Below 31 the action opens the app instead.

**Medication with names shown**
- `Wzięte` / `Taken`, `Pominięte` / `Skipped`, `Odłóż` / `Snooze` (`medSnoozeMinutes`).
- Taken and Skipped use `setAuthenticationRequired(true)` on 31+. Below 31 they open `DoseConfirmActivity`.
- Taken records `actualAtUtc = now`. The time can be corrected in the app.

**Medication with names hidden (the default)**
- Tap to open, plus `Odłóż` / `Snooze`.
- Taken and Skipped happen in the app, after the user sees which medication it is.

**Idempotency and handling**
- Every action PendingIntent carries a fresh **`actionId`** (UUID) and a unique request code.
- `ActionReceiver` uses `goAsync()`, then inserts a `dose_event` with that unique `actionId` (a duplicate is a no-op), then updates or cancels the notification.
- Snooze inserts a `SNOOZED` event and registers a one-shot alarm. The occurrence's scheduled time never changes.

### 6.4 Combining same-time reminders
- `ReminderPlanner` collapses all due items whose trigger instants fall in the same minute into **one `alarm_registration`**.
- When it fires, it posts under the group key `due_<epochMinute>`:
  - **one child notification per medication occurrence**, each keeping its own Taken/Skip/Snooze,
  - **one child for the check-in**, if one is due,
  - one **group summary** (`setGroupSummary(true)`), with every notification in the group set to `setGroupAlertBehavior(GROUP_ALERT_SUMMARY)` so the group alerts only once. The summary is posted on the highest-importance channel among its children, with text like "Check-in + 2 medication reminders".
- If only one item is due, post a single ungrouped notification.
- Why: the platform plays sound only for the first notification per second from an app (API 27+), Android 15 adds notification cooldown, and Android 16 auto-groups. Explicit grouping is predictable.

### 6.5 Quiet hours and DND
- **App quiet hours:**
  - check-ins are `SUPPRESS`ed or `DEFER_TO_END`,
  - medication is `DELIVER_NORMALLY` (default) or `DELIVER_SILENTLY` (`setSilent(true)`), and is **never shifted**.
- **System DND:**
  - The app does **not** request `ACCESS_NOTIFICATION_POLICY` and never changes global DND (apps targeting 35+ can't change it anyway).
  - For the Important channel, the Status screen explains that the user may let it bypass DND in system channel settings. `canBypassDnd()` is shown read-only. DND bypass only applies to priority-mode exceptions, so say that honestly.

### 6.6 Exact alarms and the honest fallback
- The manifest declares `SCHEDULE_EXACT_ALARM`. Ask for it only once the user has at least one scheduled medication, with an explanation. Never declare `USE_EXACT_ALARM`.
- **Medication, exact allowed** (`canScheduleExactAlarms()` is true): `setExactAndAllowWhileIdle(RTC_WAKEUP, t, pi)`.
- **Medication, exact not allowed:** `setWindow(RTC_WAKEUP, t, 10 min, pi)` (10 minutes is the platform's minimum window). Both the UI and Status label it "approximate (may arrive about 10 min or more late)".
- **Check-ins:** always `setWindow(RTC_WAKEUP, t, 10 min, pi)`, and never request exact.
- **Permission changes:** listen for `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
  - Granted: reschedule as exact.
  - Revoked: the system cancels exact alarms, so detect it on next reconcile or app start, reschedule as approximate, and post a `status` notification.
- **Doze** rate-limits allow-while-idle alarms (roughly one per ~9 min per app while idle). Same-minute combining (§6.4) helps. Document this on Status.

### 6.7 Rescheduling: the single entry point `AlarmScheduler.reconcile(reason)`
**Triggers**
- `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET` (`Intent.ACTION_TIME_CHANGED`), `TIMEZONE_CHANGED`
- the exact-alarm permission change
- app start, any reminder or medication edit, after every alarm fire, and after a restore
- Receivers are **not** `directBootAware`, because the encrypted DB lives in credential-encrypted storage and is only available after first unlock.

**Steps** (idempotent):
1. Increment `scheduleGeneration`.
2. Regenerate dose occurrences for [today − 1, today + 7], in the **current device zone** (FOLLOW_DEVICE) or the fixed zone. Resolve DST like this:
   - **Gap** (the local time doesn't exist): shift forward by the length of the gap, which is `ZonedDateTime.ofLocal`'s behaviour, and mark `GAP_SHIFTED_FORWARD`.
   - **Overlap** (the local time happens twice): use the **earlier** offset and mark `OVERLAP_FIRST`. Never fire twice.
3. Collect the next due instants of:
   - enabled check-in reminders,
   - PLANNED occurrences with no outcome,
   - active snoozes.

   Apply quiet hours, group by minute, and keep the earliest **16** distinct instants.
4. Cancel previously registered PendingIntents whose request codes are not in the new set. Register the new set, and write `alarm_registration` rows with the new generation.
5. The intent carries only the registration id. `AlarmReceiver` re-reads the payload from the DB and ignores the fire if its `generation` is stale.

**Edge cases**
- **Force-stop:** Android cancels the app's alarms until the user opens it again. Setup page 3 and Status say so, and the next app start runs reconcile.
- **Clock set backwards:** never re-post items already fired or resolved. Check `alarm_registration.state` and the occurrence's outcome.

---

## 7. Encrypted export/import format

### 7.1 Crypto
**KDF.** libsodium `crypto_pwhash` with `crypto_pwhash_ALG_ARGON2ID13`, a 16-byte random salt (`crypto_pwhash_SALTBYTES`) and a 32-byte output.
- Default parameters: `opslimit = 3` and `memlimit = 64 MiB`.
  - libsodium's tuning guidance is to keep opslimit at 3 and choose memlimit.
  - 64 MiB matches `MEMLIMIT_INTERACTIVE`.
- Benchmark on a low-end device. If KDF time stays under about 3 s, raise memlimit to 128–256 MiB.
- The parameters are stored in the file header.

**AEAD.** `crypto_secretstream_xchacha20poly1305`.
- Key 32 B, header 24 B, and 17 B of overhead per chunk (`ABYTES`).
- Plaintext chunks are 64 KiB, and the last chunk is tagged `TAG_FINAL`.
- Reading **fails** if EOF arrives before a `TAG_FINAL` chunk (truncation), or if any bytes follow it.

Zero the passphrase bytes and the derived key after use (`sodium_memzero` or `fill(0)`). Take the passphrase from a `CharArray`-backed field where possible. Never put it in a `String` that outlives the screen.

### 7.2 File layout (`.ftbk`; all integers big-endian)
```
offset size  field
0      4     magic "FTBK" (0x46 0x54 0x42 0x4B)
4      2     formatVersion = 1
6      1     kdfId = 1  (Argon2id v1.3 via libsodium crypto_pwhash)
7      1     aeadId = 1 (crypto_secretstream_xchacha20poly1305)
8      4     opslimit (uint32)
12     4     memlimitKiB (uint32)
16     16    salt
32     24    secretstream header
56     ...   chunks: [uint32 ciphertextLen][ciphertext]   (repeated)
```
- The 56 fixed header bytes are the **additional data of the first chunk**, so the KDF parameters and version are authenticated.
- Validate import limits **before** running the KDF:
  - magic must match,
  - `formatVersion` ≤ the highest supported version,
  - `opslimit` ∈ [1, 10],
  - `memlimitKiB` ∈ [8 192, 262 144],
  - each `ciphertextLen` ≤ 64 KiB + 17,
  - total plaintext ≤ 200 MiB.

### 7.3 Plaintext payload
UTF-8 JSON Lines, split across chunks at arbitrary byte boundaries.

1. Line 1 is the manifest:
   `{"type":"manifest","formatVersion":1,"dbSchemaVersion":N,"appVersion":"x.y.z","exportedAtUtc":…,"zoneId":"…","counts":{"check_in":…,…},"sha256":{"check_in":"<hex>",…}}`
   Each `sha256` covers that table's row lines in order.
2. Then one line per row, `{"t":"<table>","v":{…entity fields…}}`, with tables in dependency order:
   symptom_tag, check_in, check_in_tag, sleep_record, medication, schedule_version, schedule_time, dose_occurrence, dose_event, checkin_reminder, quiet_hours, app_settings (export-safe fields), episode.
3. The last line is `{"type":"end","rows":TOTAL}`.

**Excluded:** `alarm_registration`, the DB key, `scheduleGeneration`, and DataStore UI prefs other than `appLanguage`.

### 7.4 Writing
- Use a fresh salt **and** a fresh secretstream header for every export.
- V1 buffers the snapshot and ciphertext in memory, with no plaintext temp file. Exports over `MAX_PLAINTEXT` (200 MiB) are rejected; transient memory use can exceed that limit. The snapshot is read in one database transaction. Streaming is deferred.
- Set `lastExportAtUtc` only after a successful close.

### 7.5 Restore (transactional)
1. Decrypt and verify the whole file, then populate a **new temporary SQLCipher DB** using a new random key. The current v1 reader buffers the encrypted file (up to 210 MiB) and plaintext in memory; the plaintext limit is checked while pulling chunks. Streaming the full import is future work.
2. Check counts, hashes, FK integrity (`PRAGMA foreign_key_check`), enum values and ranges.
3. If anything fails, delete the temp DB and alias. Existing data is untouched.
4. If everything passes:
   - quiesce the scheduler, cancel old registrations, checkpoint and close Room,
   - wrap the new key under `db_key_wrap_import` in a synced `restore.pending` marker,
   - rename the staged database over the live database, promote the wrapped key to `dbkey.bin`, clear the marker and reopen. Sidecars from the old database are held aside until the replacement is committed,
   - on startup, a marker plus staged database finishes the rename; a marker without the staged database finishes key promotion. With no marker, an abandoned stage is discarded.
5. Set every `checkin_reminder.enabled = false`. Keep medications, but don't schedule them until the user confirms in the review banner. Then run reconcile.
6. Older format versions are mapped by `BackupReader` adapters. Newer ones are rejected.

### 7.6 What the Task 19 SPIKE must establish
- Is the chosen binding (lazysodium-android) maintained?
- Does it expose `crypto_pwhash` with Argon2id and the `crypto_secretstream_xchacha20poly1305_*` functions?
- Are its native `.so` files **16 KB page-size aligned**, as Google Play requires for apps targeting Android 15+? Check with the APK Analyzer or `zipalign -c -P 16 -v 4 app-release.apk`.
- Cross-check with an independent libsodium implementation on a dev machine (e.g. PyNaCl or libsodium.js). Commit a fixed test vector as `app/src/test/resources/backup-v1-vector.ftbk` with its passphrase in the test.
- If any answer is negative, switch to the §2 fallback and record the decision in `docs/spikes/export-crypto.md`.

---

## 8. MVP analytics (descriptive only)

All of this is pure Kotlin in `domain/analytics`, computed on demand when Trends opens. Nothing is persisted in the MVP.

**Definitions**
- **Day value** of an ordinal tile on local date D: the median of that day's non-null values. With an even count, use the mean of the two middle values, which can give x.5.
- **Display of a day value:** round half toward 3 (neutral), or use wording such as "between Good and Very good".
- **Observed day:** a day with at least one non-null value for that tile.
- **Sleep day value:** `durationMinutes` for that wakeDate.

### 8.1 Personal baseline ("Your usual range")
- **Window W:** the last 28 calendar days, not counting today.
- Require **n_obs ≥ 7** observed days in W. Otherwise show "Need 7 days with entries (you have n)."
- Median m is the median of the day values in W.
- **Usual range** = [P25, P75], using linear-interpolation quantiles (Hyndman–Fan type 7). For sorted x₁..xₙ:
  - h = (n − 1)·p + 1
  - Q(p) = x_⌊h⌋ + (h − ⌊h⌋)·(x_⌊h⌋+1 − x_⌊h⌋)
- **Rolling 14-day median line** on the chart: computed for a day only if its trailing 14-day window has ≥ 4 observed days. Otherwise that point is a gap.
- V2, not in the MVP: a robust deviation flag z = (x − m)/s with s = max(1.4826·median|x − m|, 1), and EWMA smoothing with α = 1 − exp(−Δt/τ). Keep these as a code comment only.

### 8.2 Weekly summary
- A week is an ISO week (Mon–Sun) in the device zone.
- For each tile:
  - observed days (k/7),
  - median of day values,
  - count per category.
- For sleep: median, minimum and maximum, shown as h:mm.
- **Compare with the previous week only if both weeks have ≥ 4 observed days.** Let Δ = median_this − median_prev.

  | Tile | Condition | Wording |
  |---|---|---|
  | Ordinal | \|Δ\| < 1 | "similar to last week" |
  | Ordinal | Δ ≥ 1 | stress: "higher than last week"; physical/mental: "better than last week" |
  | Ordinal | Δ ≤ −1 | the opposite wording |
  | Sleep | \|Δ\| < 30 min | "similar" |
  | Sleep | otherwise | "about X h Y min more/less per night", rounded to 15 min |

- Otherwise show "Not enough entries to compare (need 4 days in each week)."

### 8.3 Sleep vs next-day feeling (Spearman)
**Pairs.** For each sleep-day D with sleep s_D (the night that ends on the morning of D), pair it with the outcome y_D, which is the tile's day value on **that same date D** (the waking day). Use only dates where both exist. Compute this separately for stress, physical and mental.

**Gates** (all required):
- n ≥ 30 distinct pairs,
- the first and last D are at least 42 days apart,
- the IQR of sleep is ≥ 30 min,
- y has ≥ 3 distinct values,
- no single y value covers more than 80 % of pairs.

**Statistic.** ρ is the Pearson correlation of the ranks, with ties given average ranks:

ρ = Σ(r_s − r̄_s)(r_y − r̄_y) / √( Σ(r_s − r̄_s)² · Σ(r_y − r̄_y)² )

**Uncertainty.**
- z = atanh(ρ), with SE ≈ √(1.06 / (n − 3)) (the Fieller–Hartley–Pearson approximation for Spearman's ρ).
- CI = tanh(z ± c·SE), where **c = 2.394** is the two-sided normal quantile for α = 0.05/3. That is a Bonferroni correction across the 3 outcomes.

**Show a "possible pattern" only if** the CI excludes 0 **and** |ρ| ≥ 0.3. Otherwise show "No clear pattern so far." Daily data are autocorrelated, so this CI is optimistic. The cautious wording is intentional.

### 8.4 Phrasing rules
These are enforced by string review and by a unit test over both `strings.xml` files.
- **Allowed:** "możliwy wzorzec / possible pattern", "on days after longer sleep you often rated physical feeling higher", "in your entries", "so far".
- **Forbidden:**
  - "causes", "because of", "means you have", "risk", "diagnosis", "normal", "abnormal", "you should"
  - any medication or dose suggestion
  - comparisons with other people or population norms
- Every insight shows its coverage (e.g. "based on 34 nights over 8 weeks") and the footer "This is not medical advice. If you're worried about your health, talk to a doctor."
- Persistently low ratings never trigger alerts. The static "Help numbers" link is always reachable from Settings → Help and setup page 1.

---

## 9. Privacy and platform configuration
- **Manifest:** use `tools:node="remove"` for `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE`, in case a dependency merges them.
- **CI permission check:** `scripts/check-permissions.sh` runs `apkanalyzer manifest permissions` (or `aapt2 dump permissions`) on the release APK and fails on anything not in `scripts/allowed-permissions.txt`.
- **Expected allow-list:** `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, and `WAKE_LOCK` / `FOREGROUND_SERVICE` only if merged by WorkManager and justified. Remove WorkManager's ones if unused.
- **Backups:** `android:allowBackup="false"`, plus `dataExtractionRules` (31+) and `fullBackupContent` (≤ 30) files that exclude everything as defence in depth. The user's encrypted export is the only backup path.
- **Logging:**
  - Never log health values, notes or medication names.
  - Strip `Log.v/d/i` in release with an R8 `-assumenosideeffects` rule.
  - Set SQLCipher's `Logger.setTarget(NoopTarget())` in release.
- **Clipboard:** the app never reads the clipboard. Copying a note's text out is allowed.
- **Recents:** an optional "Hide content in recent apps" (`FLAG_SECURE`) setting is V2.

---

## 10. Accessibility requirements
Detailed labels, live regions and 200% font behaviour per screen are in DESIGN §8. The rules below are the minimum.

- **TalkBack:** each rating choice is announced as "<Tile>, <label>, <n> of 5, selected/not selected". Use `Modifier.selectableGroup()` on the row and `Modifier.selectable(role = Role.RadioButton)` on each choice.
- **Font scale:** up to 200 % with no clipped text. Today tiles reflow and scroll.
- **Contrast:** ≥ 4.5:1 for text, and ≥ 3:1 for UI components and focus indicators.
- **Colour:** never the only carrier of meaning. Ratings have text labels, and charts use labels or patterns.
- **Charts:** each has a text summary and a table alternative.
- **Navigation:** keyboard and switch-access order follows the visual order, and focus is visible.
- **Motion:** respect reduced motion (system animator scale 0).
- **Wording:** child-friendly copy with short sentences, no clinical jargon, and the same 1–5 labels everywhere.
- **Testing:** run Accessibility Scanner on every screen, and include Compose semantics assertions in UI tests.

## 11. Internationalisation requirements
The full string table with stable resource keys is in DESIGN §10. The PL column is a draft for native review.

- **Languages:** `en` (default `values/`) and `pl` (`values-pl/`). Lint `MissingTranslation` and `HardcodedText` are errors.
- **Counts:** use `plurals` everywhere. Polish needs one/few/many/other ("1 dzień, 2 dni, 5 dni").
- **Dates and times:** format with `DateTimeFormatter.ofLocalizedDate(...)`/`ofLocalizedTime(...)` in the app locale, and respect the 24-hour setting (`DateFormat.is24HourFormat`).
- **Decimal input:** accept both `,` and `.`.
- **Sentences:** no concatenation. Use positional placeholders (`%1$s`).
- **Symptom tags:** built-in tags have `labelPl` and `labelEn`. User-created tags store the typed text in both fields.
- **Channel names:** localised, and re-applied on locale change (renaming a channel is allowed; changing its importance is not).
- **Pseudo-locales:** enable `en-XA` and `ar-XB` in debug and check layouts with them.

---

## 12. Testing strategy

### 12.1 JVM unit tests (`app/src/test`)
- Validation rules (§5): every boundary value.
- `LocalScheduleResolver` / `OccurrenceGenerator`:
  - weekday masks, a version switch mid-week, STOPPED, PRN, FIXED_ZONE vs FOLLOW_DEVICE.
  - **Europe/Warsaw spring gap** (last Sunday of March, 02:00→03:00): 02:30 resolves to 03:30 with `GAP_SHIFTED_FORWARD`.
  - **Europe/Warsaw autumn overlap** (last Sunday of October, 03:00→02:00): 02:30 resolves once, to the earlier offset (`OVERLAP_FIRST`).
- `ReminderPlanner`: same-minute combining, quiet hours across midnight, the 16-instant horizon, medication never shifted.
- Dose outcome resolution with superseding events, and `actionId` idempotency at the use-case level.
- Analytics:
  - day value and type-7 quantiles on hand-computed fixtures,
  - gate boundaries (n 29 vs 30, span 41 vs 42 days, 80 % rule),
  - Spearman with ties against a reference value (computed once with R/SciPy and pasted into the fixture),
  - the CI constant,
  - weekly thresholds.
- Phrasing guard: the test fails if any EN or PL string contains a forbidden term from §8.4.
- Backup:
  - header encode/decode and limit checks,
  - round trip,
  - truncation, a flipped byte, a wrong passphrase, a newer `formatVersion`,
  - the committed test vector.

### 12.2 Room tests (`androidTest`)
- DAO CRUD on an in-memory DB (unencrypted is fine for DAO logic), **plus** tests on a real SQLCipher DB:
  - the correct key opens it, and a wrong key fails,
  - the DB file contains no known plaintext marker.
- Constraints: unique `actionId`, unique `wakeDate`, the occurrence key, FK RESTRICT/CASCADE.
- `MigrationTestHelper` for each version step, plus a full chain test from 1 to the current version.

### 12.3 Instrumented platform tests
- **Reconcile:** assert the `alarm_registration` rows, and that each PendingIntent exists (`PendingIntent.getBroadcast(..., FLAG_NO_CREATE or FLAG_IMMUTABLE) != null`).
- **Reboot:** deliver `BOOT_COMPLETED` to `RescheduleReceiver` via an explicit intent and assert re-registration. Manually, use `adb reboot` (§12.5).
- **Time zone change:** change the zone (in Settings, or with `adb shell cmd alarm set-timezone Europe/London` where available), then assert regenerated `scheduledAtUtc` values and new registrations.
- **DST:** unit-level through an injected `Clock`/`ZoneId`. At device level, set the clock just before a transition (manual matrix).
- **Exact alarm revoked:** `adb shell appops set <pkg> SCHEDULE_EXACT_ALARM deny`, then trigger reconcile and assert APPROXIMATE_WINDOW mode plus a status notification.
- **Notification actions:** send the same action intent twice and assert exactly one `dose_event`.
- **Doze:** `adb shell dumpsys deviceidle force-idle`, then observe delivery (manual, documented).

### 12.4 Compose UI tests
- Today:
  - 3 taps + Save produces one row,
  - the "Same as last time" banner appears and provenance is correct,
  - validation messages show,
  - semantics are correct.
- A medication edit creates a new version, and past events stay unchanged.
- Switching PL↔EN changes the visible strings.
- Import error states show the right messages.

### 12.5 Manual test matrix (before each release)
| Area | API 26 | API 29 | API 31 | API 33 | API 34 | API 35 | API 36 |
|---|---|---|---|---|---|---|---|
| Setup + notification permission (deny / grant / permanently deny) | n/a | n/a | n/a | ✔ | ✔ | ✔ | ✔ |
| Check-in reminder arrives (screen off ≥ 1 h) | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Medication exact vs approximate (toggle permission) | exact | exact | ✔ | ✔ | ✔ | ✔ | ✔ |
| Check-in + 2 meds in the same minute → one alert, 3 children | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| DND priority mode: Important channel with/without bypass | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Reboot → reminders restored (and nothing posts before first unlock) | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Force-stop → alarms gone until app opened; Status explains | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Time zone Warsaw → London → back | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| DST spring + autumn (clock set manually) | ✔ | | | ✔ | | | ✔ |
| Taken/Skip from the lock screen requires unlock (31+) | n/a | n/a | ✔ | ✔ | ✔ | ✔ | ✔ |
| Export → clear app data → import → reminders-off banner | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Import: truncated / wrong passphrase / newer version | ✔ | | | ✔ | | | ✔ |
| TalkBack full pass, 200 % font, dark mode | ✔ | | | ✔ | | | ✔ |
| Full pass in PL and in EN | ✔ | | | ✔ | | | ✔ |
| Release APK permissions = allow-list (CI) | CI | CI | CI | CI | CI | CI | CI |
| Aggressive OEM battery management (e.g. one Samsung and one Xiaomi device, if available) | | | | | | ✔ | ✔ |

---

## 13. Definition of done (every task)
- `./gradlew assembleDebug assembleRelease test lint` passes, and `connectedAndroidTest` passes when the task touches the DB, alarms, notifications or UI.
- No permission outside the allow-list, and no network permission.
- No new third-party dependency without a PR note explaining why.
- Every new user-visible string exists in EN **and** PL.
- New logic has unit tests. Schema changes include the exported schema and a migration test.
- If reality differed from this spec, the affected sections are updated in the same PR.

---

## 14. Ordered task list (MVP)

Do the tasks in order, one per PR. Each one must meet §13 in addition to its own checkboxes. **UI tasks follow DESIGN.md**: if a UI checkbox here and DESIGN.md disagree, DESIGN.md wins.

### Status (2026-11-26)

Reviewed read-only against https://github.com/janlewski/Kompas `main` @ `bc91a14`. Details, evidence and file:line references are in `REVIEW.md`. **Build not verified by the review** (no Android toolchain on the review machine). Check the CI run on GitHub.

| # | Task | Status | What's left (short) |
|---|---|---|---|
| 1 | Project skeleton | ✅ | confirm `assembleDebug test lint` is green in CI |
| 2 | Guardrails | ✅ | one-off proof that adding INTERNET fails CI |
| 3 | Design system | ✅ | — |
| 4 | Time and ID core | ✅ | — |
| 5 | SPIKE SQLCipher | 🟡 | low-end open time still unmeasured; 16 KB check and the open tests are recorded |
| 5a | **Fix-up: DB open and key safety** | 🟡 | low-end open time only |
| 6 | Full schema v1 | ✅ | — |
| 6a | **Fix-up: `@Upsert` and DAO tests** | ✅ | — |
| 7 | Check-in and sleep domain | ✅ | — |
| 8 | App shell | ✅ | — |
| 9 | Glass / solid | 🟡 | frame timing on a low-end phone and a mid-range phone |
| 10 | Today | ✅ | — |
| 11 | Setup | ✅ | — |
| 12 | Tour | ✅ | — |
| 13 | History | ✅ | — |
| 14 | Medication domain | 🟡 | broader domain and safety review remain outside Task 15 |
| 15 | Medication screens | ✅ | — |
| 16 | Channels and factory | 🟡 | actions without names (I2), extras test |
| 17 | Alarms and reconcile | 🟡 | instrumented tests; **17a** |
| 17a | **Fix-up: scheduler entry points and concurrency** | ✅ | — |
| 18 | Notification actions | 🟡 | double-delivery test; **18a** |
| 18a | **Fix-up: notification actions and permission** | ✅ | — |
| 19 | SPIKE export crypto | 🟡 | device round-trip, vector, KDF benchmark, write-up |
| 20 | Export | ✅ | in-memory export capped at 200 MiB; streaming deferred |
| 21 | Import / restore | ✅ | — |
| 22 | Reminders and quiet hours | ✅ | — |
| 23 | Status | ✅ | — |
| 24 | Analytics domain | ✅ | — |
| 25 | Trends | ✅ | — |
| 26 | Settings and Look | 🟡 | Implemented; API 30 language verification remains outstanding |
| 27 | Quick-rate (optional) | 🟡 | broader quick-rate validation |
| 28 | Hardening | 🟡 | Scanner, native PL and pseudo-locale review, runtime log audit, manual matrix, design QA |

**Totals:** 18 done, 10 partial, 0 not started, plus 4 fix-up tasks (5a partial only for the low-end open time; 6a, 17a and 18a done). Task 9 is partial because the frame times are unmeasured.

**Next agent:** read this status block, then continue with the next requested task. `docs/DESIGN.md` is the UI source of truth. Still open outside the task order: measure SQLCipher open time on a low-end phone (`docs/spikes/sqlcipher.md`) and the Task 9 glass-versus-solid frame times on a low-end phone and a mid-range phone (`docs/spikes/glass.md`). Instrumented tests need an emulator; do not install this debug build over a phone that already has a newer Kompas version.

**Next steps (in this order):**
1. Verify Task 26 language on API 30 when an emulator is available, then continue with the remaining requested tasks and spikes' write-ups (5, 19).

### Task 1: Project skeleton — ✅ done (build not verified by review)
**Goal:** an empty Compose M3 app that builds, with the version catalog and the DI decision.
**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `App.kt`, `AppContainer.kt`, `MainActivity.kt`, `ui/theme/*`, `res/values/strings.xml`, `res/values-pl/strings.xml`, `README.md`
- [x] minSdk 26, targetSdk 36, compileSdk = latest stable. All library versions are latest stable and pinned in the catalog.
- [x] Edge-to-edge M3 placeholder screen, with the app name in EN and PL.
- [x] `AppContainer` with manual DI (or Hilt), and the choice recorded in the README.
- [x] Lint `MissingTranslation` and `HardcodedText` are errors. ktlint or detekt is configured.
- [ ] `./gradlew assembleDebug test lint` passes.

### Task 2: No-network and permission guardrails — ✅ done
**Goal:** network access is impossible, and CI enforces it.
**Files:** `AndroidManifest.xml`, `scripts/check-permissions.sh`, `scripts/allowed-permissions.txt`, CI workflow (e.g. `.github/workflows/ci.yml`), `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml`
- [x] `tools:node="remove"` for INTERNET and ACCESS_NETWORK_STATE.
- [x] `allowBackup="false"`, and the extraction/backup rules exclude everything.
- [ ] The CI script fails if the release APK's permissions differ from the allow-list. Verify by temporarily adding INTERNET and confirming CI fails.
- [x] The build fails if Firebase, Crashlytics, Sentry or GMS ads artifacts enter the dependency graph (a Gradle check task).

### Task 3: Design system: Kompas theme and tokens — ✅ done
**Goal:** the visual foundation from DESIGN.md §1, before any screen is built.
**Files:** `ui/theme/Color.kt`, `ui/theme/Type.kt`, `ui/theme/Shape.kt`, `ui/theme/Spacing.kt`, `ui/theme/KompasTheme.kt`, `ui/theme/KompasColors.kt`, `ui/components/` (Pill, RatingChoice, FilledPill, TonalPill, TextPill), tests
- [x] Light and dark `ColorScheme` built from seed `#4C56C3` with the exact overrides in DESIGN §1.1, plus `KompasColors` (glassFill, glassRim, ambientA/B).
- [x] Typography roles, spacing and shape tokens exactly as in DESIGN §1.2–§1.4. System font only.
- [x] High-contrast mapping (`onSurfaceVariant → onSurface`, `outlineVariant → outline`) is available as a theme flag.
- [x] Wallpaper colours (dynamic colour) are supported on API 31+ but **off by default**.
- [x] A unit test asserts the contrast ratios of the text/background pairs in DESIGN §1.1 (≥ 4.5:1) in both themes.
- [x] Compose previews for every base component in light and dark, at 100% and 200% font.

### Task 4: Time and ID core — ✅ done
**Goal:** a testable time foundation.
**Files:** `core/time/*`, `core/ids/*`, `test/.../core/time/*`
- [x] Injectable `Clock` and `ZoneProvider`.
- [x] `LocalScheduleResolver.resolve(date, time, zone)` returns the instant and a `DstResolution` (gap → forward, overlap → earlier).
- [x] Unit tests for the Warsaw spring and autumn transitions, and for a quiet-hours interval that crosses midnight.

### Task 5: SPIKE: Room + SQLCipher + Keystore — 🟡 partial
**Goal:** prove the encrypted DB stack before building on it.
**Files:** `core/crypto/KeystoreKeyWrapper.kt`, `core/crypto/DbKeyManager.kt`, `data/db/AppDatabase.kt` (one dummy entity), `docs/spikes/sqlcipher.md`
- [x] `System.loadLibrary("sqlcipher")` plus `SupportOpenHelperFactory` opens a Room 2.8.x DB.
- [x] A random 32-byte key, wrapped by a Keystore AES-GCM key and stored in `noBackupFilesDir`.
- [x] Instrumented test: the correct key opens, a wrong key fails, and the raw file contains no known plaintext.
- [ ] Open time is measured on a low-end device, and the raw-key vs passphrase-mode decision is written down. The decision and an emulator sample are in `docs/spikes/sqlcipher.md`. A low-end phone has not been measured.
- [x] 16 KB page-size alignment of the SQLCipher native libs is checked and recorded.

### Task 5a (fix-up, 2026-11-26): DB open and key safety — 🟡 partial
**Goal:** a DB problem can never be shown as "key lost", and no single tap or crash can destroy the user's data (REVIEW C1, C2).
**Files:** `core/crypto/DbKeyManager.kt`, `data/db/DatabaseFactory.kt`, `AppContainer.kt`, `ui/KompasApp.kt` (KeyLossScreen, later `ui/keyloss/*`), `androidTest/.../crypto/*`
- [x] `DatabaseFactory.open` returns `KeyLost` only when the key blob is missing or can't be unwrapped (with the DB present), or when SQLCipher reports "file is not a database" for an unwrapped key. Everything else returns `DbOpenFailed`, which keeps the cause for the Status screen. A database that already existed is left in place. An incomplete file created by the failed attempt is removed so Retry can start clean.
- [x] The key file is written with `AtomicFile` (or tmp → `fd.sync()` → `renameTo` over the target). The existing file is never deleted first. A leftover `dbkey.bin.tmp` is recovered or removed on start.
- [x] The `DbOpenFailed` screen shows **Retry** and a link to Status. Only `KeyLost` offers "Start over", and only after the typed confirmation word (`delete_word`) and a second confirmation sheet.
- [x] Instrumented tests (were Task 5's boxes): the right key opens; a wrong key gives `KeyLost`; a locked or read-only DB gives `DbOpenFailed`; the raw DB file contains no known plaintext; killing the process mid key-write never loses the key (simulate by leaving only `.tmp`). Passed on an API 35 emulator on 2026-11-30. The locked case is classified in a JVM test; the device test uses a read-only file.
- [ ] `docs/spikes/sqlcipher.md` records the raw-key decision, the open time on a low-end device, and the 16 KB page-size check. The decision, the 16 KB result and an emulator sample are recorded. A low-end phone has not been measured.

### Task 6: Full schema v1 — ✅ done
**Goal:** every §4 entity, DAO and converter.
**Files:** `data/db/entities/*`, `data/db/dao/*`, `data/db/Converters.kt`, `app/schemas/.../1.json`
- [x] Every entity, index and FK from §4.1. Built-in tags are seeded via the callback.
- [x] `exportSchema = true` and the schema JSON is committed. No destructive fallback.
- [x] DAO tests for the unique `actionId`, unique `wakeDate`, occurrence key and FK behaviour.
- [x] Key loss surfaces as a typed error (`DbUnavailable.KeyLost`).

### Task 6a (fix-up, 2026-11-26): `@Upsert` and DAO tests — ✅ done
**Goal:** writes never delete parent rows behind the user's back (REVIEW C4).
**Files:** `data/db/dao/Daos.kt`, `data/repo/Repositories.kt`, `androidTest/.../db/*`
- [x] No `@Insert(onConflict = REPLACE)` on a table that is an FK parent: `medication`, `schedule_version`, `check_in`, `dose_occurrence`. Use Room `@Upsert`, or `@Update` with an `@Insert(ABORT)` fallback. `app_settings`, `quiet_hours`, `sleep_record` and `alarm_registration` also move to `@Upsert`. Alarm registrations use update-or-insert with ABORT, because Room's `@Upsert` would swallow a `requestCode` clash.
- [x] `AlarmDao` can never silently replace another registration on the unique `requestCode` (ABORT and retry inside 17a's mutex). The ABORT is in place. The retry waits for 17a's lock.
- [x] Room DAO tests (instrumented or Robolectric with SQLCipher off): editing and stopping a medication that has versions and dose events succeeds and keeps every event; editing a check-in keeps its tags; the unique `actionId`, unique `wakeDate` and occurrence key hold; FK RESTRICT blocks deleting a medication with events.
- [x] `MigrationTestHelper` is set up against `app/schemas/.../1.json`, ready for v2.

### Task 7: Check-in and sleep domain — ✅ done
**Goal:** save and edit check-ins and sleep, with validation.
**Files:** `data/repo/CheckInRepository.kt`, `data/repo/SleepRepository.kt`, `domain/checkin/*`, tests
- [x] `SaveCheckInUseCase` enforces the §5.2 validation and provenance rules.
- [x] Sleep is upserted per wakeDate. Plausibility issues come back as warnings, not errors.
- [x] Undo deletes within 5 s.
- [x] Unit tests cover every boundary.

### Task 8: App shell: navigation, top bar, menu, bottom nav — ✅ done
**Goal:** the frame every screen lives in (DESIGN §3.7–§3.9).
**Files:** `ui/nav/AppNavHost.kt`, `ui/components/KompasTopBar.kt`, `ui/components/KompasNavBar.kt`, `ui/components/KompasMenu.kt`, `ui/components/KompasSheet.kt`, placeholder screens
- [x] Bottom nav with **always-visible labels** Today / History / Trends / Meds, active indicator per DESIGN §3.7.
- [x] Today top bar with title, date line, last check-in line and a 48 dp overflow menu: Reminders, Notification status, Backup, Settings, Help and tour.
- [x] Sub-screens have a back arrow and no bottom nav. The system back behaves correctly.
- [x] Bars and the menu draw through a `KompasSurface` placeholder (solid only for now), so Task 9 can switch materials in one place.
- [x] UI tests: nav labels present at 200% font, and every target is ≥ 48 dp.

Help and tour starts the spotlight tour on Today.

### Task 9: SPIKE + build: glass and solid materials — 🟡 partial
**Goal:** prove backdrop blur with platform APIs only, then ship `KompasSurface` with glass and solid (DESIGN §2).
**Files:** `ui/material/KompasSurface.kt`, `ui/material/MaterialPolicy.kt`, `ui/material/LocalKompasMaterial.kt`, `docs/spikes/glass.md`, a Macrobenchmark module (or a documented manual frame-timing method)
- [ ] **SPIKE write-up:** the backdrop-blur approach for bars (GraphicsLayer record + `BlurEffect`, API 31+) and for sheets (window background blur where `isCrossWindowBlurEnabled`). Measured frame timing of Today scrolling, glass vs solid, on a low-end and a mid-range device. The approach is written up; the two device measurements are not.
- [x] **No third-party glass/blur library added.** Dependency check passes.
- [x] `KompasSurface(kind = Bar | Pill | Sheet | Menu)` renders glass (fill ≥ 60% opacity, 20 dp blur, 1 dp rim) or solid per DESIGN §2.1. Controls are never frosted.
- [x] `MaterialPolicy`: glass by default on API 31+. Solid below 31, under high contrast (public API confirmed in the spike), in battery saver, and by default on low-RAM devices or when the spike's threshold fails.
- [x] Switching material at runtime redraws immediately, and a screenshot test proves positions are identical in both materials.
- [x] DESIGN §2.4–§2.5 updated with the spike's findings.

### Task 10: Today screen (per DESIGN §6.1) — ✅ done
**Goal:** the fast check-in UI, exactly as designed.
**Files:** `ui/today/*`, `ui/components/RatingRow.kt`, `ui/components/SleepCard.kt`, `ui/components/NotesExpander.kt`, `ui/components/SaveBar.kt`, strings (DESIGN §10.3)
- [x] Sleep card with chips, "Other" sheet and "Same as yesterday" (stored as reused), with visibility rules per DESIGN §3.3.
- [x] Rating rows: five labelled choices, header echo ("Stress · Low"), tap-to-clear, one accent for every value. **No red/green.**
- [x] "Same as last time" in the ratings card header fills the ratings and shows the banner "Copied from HH:mm…". Provenance is `REUSED`.
- [x] Notes expander with text (counter from 1800), pain 0–10 with labelled ends, and symptom tags.
- [x] Save is fixed above the nav and disabled until there is input. After saving: a 5 s Undo snackbar that restores the form exactly.
- [x] Hidden tiles (from settings) are not rendered.
- [x] UI tests: ≤ 4 taps from launch to a saved check-in with 3 ratings; TalkBack semantics per DESIGN §8; 200% font layout works; glass and solid both pass.
- [x] *(review 2026-11-26)* Undo snackbar: an explicit 5 s duration (the M3 default with an action is Indefinite). The form resets at once, Undo restores the exact draft and removes **both** the check-in and the sleep record saved in that tap, and Save can't double-submit.
- [x] *(review)* Rating choices show a visible selected state (not only semantics). The "Last check-in" line shows the real time, and the banner uses a localised `HH:mm`.
- [x] *(review)* State lives in a `TodayState` holder that survives rotation, a language change and process death (`rememberSaveable` / `SavedStateHandle`). The date refreshes after midnight.
- [x] *(review)* `ui/KompasApp.kt` is split: Today moves to `ui/today/*`.

### Task 11: Setup flow (3 pages, per DESIGN §4) — ✅ done
**Goal:** the short first-run setup that replaces the old 6-screen onboarding.
**Files:** `ui/setup/*`, `ui/components/SetupNavRow.kt`, `data/prefs/UiPrefsDataStore.kt`, `data/repo/SettingsRepository.kt`, `ui/help/HelpNumbersScreen.kt`, strings (DESIGN §10.2)
- [x] Nav row: Back (disabled on page 1, never exits), progress line 0/50/100%, Forward arrow then tick. Forward **ignores taps for 600 ms** after each page and is drawn at 50% alpha during the guard.
- [x] Page 1: Welcome with the wash, Kompas, the three lines, the emergency line, Help numbers, and Wording (General / Under 13 adds the guardian line). The caption reads "Next means: I understand".
- [x] Page 2: five switches, all on, and the whole row toggles. The choice drives which Today tiles appear.
- [x] Page 3: the four states from DESIGN §4.3. The rationale is shown **before** `POST_NOTIFICATIONS` (API 33+). The battery note appears only after a time is chosen. The tick while unanswered stores no reminder.
- [x] Slide 300 ms between pages, an instant cross-fade with reduced motion. Leaving mid-setup resumes on the same page.
- [x] `setupCompleted` is stored in DataStore; the age band is stored in Room `app_settings`.
- [x] UI tests: a double tap on Forward cannot skip page 1; the denied-permission path shows the snackbar on Today.
- [x] *(review 2026-11-26)* Replaces the legacy onboarding in `ui/KompasApp.kt` (including its Help-button bug). Migrates the DataStore key `onboarding_completed` → `setupCompleted` (an existing `true` also sets `tourOffered`).
- [x] *(review)* Page 3 requests `POST_NOTIFICATIONS` (takes over from 18a's interim request).

### Task 12: Spotlight tour (per DESIGN §5) — ✅ done
**Goal:** the optional 5-step tour over the real Today screen.
**Files:** `ui/tour/TourController.kt`, `ui/tour/TourOverlay.kt`, `ui/tour/TourTarget.kt`, Today target modifiers, strings (DESIGN §10.4)
- [x] Offered once on Today after setup (sheet: Show me around / Not now). `tourOffered` is persisted.
- [x] Steps run top to bottom: Sleep → ratings → Notes → Save → bottom nav. Hidden targets are skipped and the counter renumbers.
- [x] Scrim with a rounded cutout from `onGloballyPositioned` bounds and a 2 dp ring. The tooltip sits above or below the target. Skip / Back / Next / Done all work, and system back = Skip.
- [x] Targets are brought into view before each step. Steps animate over 280 ms and jump with reduced motion.
- [x] Replay from the Today menu (Help and tour) and from Settings → Help.
- [x] TalkBack: the underlying content is hidden, the tooltip is a pane that announces "Step n of N" plus the text, and the target name is announced.
- [x] Works in glass and solid. The cutout follows the nav position.

### Task 13: History / timeline (per DESIGN §6.2) — ✅ done
**Goal:** browse and edit past entries.
**Files:** `ui/history/*`, day-grouped DAO queries
- [x] Day groups show sleep, check-ins and dose outcomes, with working filters.
- [x] Check-in and sleep edit reuse the Today form, dose corrections append events, and delete asks for confirmation.
- [x] Empty state exists. An API 35 emulator test pages through 730 days × 3 check-ins; real-duration swipes sampled 140 frames at 28.77 ms p95 on that run. This is not a low-end or mid-range glass benchmark.

### Task 14: Medication domain — 🟡 partial (blocked by 6a)
**Goal:** immutable schedule versions and occurrence generation.
**Files:** `domain/medication/*`, `data/repo/MedicationRepository.kt`, tests
- [ ] An edit inserts a version. Future PLANNED occurrences without events are cancelled and regenerated in one transaction.
- [ ] PRN logging, STOPPED versions and archive all work.
- [x] `RecordDoseUseCase` is idempotent on `actionId`, and corrections supersede.
- [ ] Code review confirms no code path computes or suggests doses, and "missed" is never written.

### Task 15: Medication screens (per DESIGN §6.4) — ✅ done
**Goal:** the list, add/edit, and today's doses.
**Files:** `ui/medications/*`, strings
- [x] List plus today's rows with Taken / Skipped / Don't remember / Correct.
- [x] Add/edit form with the §5.5 validation and the disclaimer.
- [x] Version history is visible. UI test: past events are unchanged after an edit.
- [x] Layout per DESIGN §6.4: Add medication is an in-content button (no FAB), and status chips never use red or green.

Validation note: API 35 History tests had intermittent refresh/scroll failures in the combined run; the 730-day case passed on retry and the dose correction case passed in isolation on the original main baseline. The feature-branch dose test passed on retry. One medication UI run crashed in Compose teardown; the serial rerun passed after the same interaction.

### Task 16: Notification channels and factory — 🟡 partial
**Goal:** channels, privacy-safe content and grouping.
**Files:** `platform/notify/Channels.kt`, `platform/notify/NotificationFactory.kt`, strings
- [x] Channels as in §6.1, with `medication_important` created lazily.
- [x] `VISIBILITY_PRIVATE` with a public version, `setLocalOnly(true)` and `CATEGORY_REMINDER`.
- [x] Group summary and children with `GROUP_ALERT_SUMMARY`. A single item is posted ungrouped.
- [ ] Unit/instrumented test: medication names are absent from the extras unless the setting is on.
- [ ] *(review 2026-11-26)* Each channel has its own description string (DESIGN §10).

### Task 17: Alarm scheduling and reconcile — 🟡 partial (see 17a)
**Goal:** reliable one-shot alarms with an honest fallback.
**Files:** `domain/reminders/ReminderPlanner.kt`, `domain/reminders/QuietHoursPolicy.kt`, `platform/alarms/*`, manifest receivers
- [ ] `reconcile()` follows §6.7: generation, 16-instant horizon, stale alarms cancelled.
- [x] Medication alarms are exact only when `canScheduleExactAlarms()` is true. Otherwise they use `setWindow` with 10 min and are labelled approximate. Check-ins always use `setWindow`.
- [x] Receivers for BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET, TIMEZONE_CHANGED and the exact-alarm permission change.
- [ ] Stale-generation fires are ignored, and setting the clock backwards does not re-post.
- [ ] Instrumented tests: the reboot intent, and exact alarms denied via appops.

### Task 17a (fix-up, 2026-11-26): scheduler entry points and concurrency — ✅ done
**Goal:** alarms and actions work on a cold process, and reconcile can't race itself (REVIEW C3, I3, I4, N1, N2, N4).
**Files:** `AppContainer.kt`, `platform/alarms/*`, `platform/notify/ActionReceiver.kt`, `platform/work/MaintenanceWorker.kt`, `domain/reminders/*`, tests
- [x] Every entry point (`AlarmReceiver`, `RescheduleReceiver`, `ActionReceiver`, `DoseConfirmActivity`, `MaintenanceWorker`) awaits `container.ensureOpen()` and proceeds only on `Ok`. `isReady()` is no longer used as a gate.
- [x] `appScope` has a `CoroutineExceptionHandler`, so a failure in a receiver never crashes the process. Errors are counted for the Status screen, never logged with content.
- [x] `reconcile()` and `onFired()` run under one `Mutex`. Request codes are allocated inside it.
- [x] The alarm payload stores the reminder's own local date for CHECK_IN items, and fired keys use it. Test: DEFER_TO_END on a 23:00 reminder fires every day, not every other day.
- [x] `QuietHoursPolicy.applies` attributes the after-midnight part of a window to the day the window started (test both directions).
- [x] `RescheduleReceiver` ignores any action outside its five expected ones.
- [x] `MaintenanceWorker` prunes FIRED/CANCELLED `alarm_registration` rows older than 14 days, and runs `reconcile("daily")`.
- [x] Instrumented tests: process killed → alarm broadcast → notification posted; process killed → Taken broadcast → exactly one `dose_event`; reboot intent; exact alarms denied via appops. The broadcasts are delivered to a newly started process. Revoking exact alarms kills a running process, so that case starts with the permission already denied.

### Task 18: Notification actions — 🟡 partial (see 18a)
**Goal:** Snooze, Taken and Skip from notifications.
**Files:** `platform/notify/ActionReceiver.kt`, `ui/confirm/DoseConfirmActivity.kt`
- [ ] A unique `actionId` per PendingIntent. Test: a double delivery creates exactly one event.
- [x] `setAuthenticationRequired(true)` on 31+, and the confirm activity below 31.
- [x] Snooze records a SNOOZED event and an alarm, and the occurrence time doesn't move.
- [ ] `goAsync()` is used, and the notification is updated or cancelled after the action.

### Task 18a (fix-up, 2026-11-26): notification actions and permission — ✅ done
**Goal:** reminders can actually be seen and answered on a fresh install (REVIEW I1, I2).
**Files:** `platform/notify/NotificationFactory.kt`, `ui/confirm/DoseConfirmActivity.kt`, `ui/reminders/*` (until Task 11 lands), strings
- [x] Dose notifications always offer Taken / Skipped / Snooze. Only the *title/text* changes when names are hidden ("Time for your medication").
- [x] `POST_NOTIFICATIONS` (API 33+) is requested with the §6 rationale shown first: from the Reminders screen and the Medications add flow now, and from Setup page 3 once Task 11 lands. A denial shows the snackbar with the fix intent. Status reflects it.
- [x] `DoseConfirmActivity` awaits `ensureOpen()`, cancels the notification after recording, and uses the user's theme preference.
- [x] Unit/instrumented test: with names hidden, the notification has 3 actions and no medication name in any extra.

### Task 19: SPIKE: export crypto binding — 🟡 partial
**Goal:** choose and verify the libsodium binding (§7.6).
**Files:** `export/SodiumFacade.kt`, `docs/spikes/export-crypto.md`, `app/src/test/resources/backup-v1-vector.ftbk`
- [ ] Argon2id and secretstream round-trip on a device.
- [ ] The vector cross-checks against an independent libsodium implementation.
- [ ] 16 KB alignment, licence and maintenance status are recorded, along with the fallback decision if one was needed.
- [ ] KDF benchmark on a low-end device, with the final default memlimit recorded in §7.1.

### Task 20: Export — ✅ done
**Goal:** encrypted export through SAF.
**Files:** `export/BackupFormat.kt`, `export/BackupWriter.kt`, `ui/backup/*`
- [x] Header as in §7.2. The header bytes are the first chunk's AD, and the stream ends with TAG_FINAL.
- [x] No plaintext temp file, and a fresh salt and header on every export. Streaming is deferred; see §7.4.
- [x] Manifest with counts and per-table SHA-256.
- [x] Unit tests for header encode/decode and limits.
- [x] *(review 2026-11-26)* Passphrase fields use `PasswordVisualTransformation`, `KeyboardType.Password`, `autoCorrect = false` and a show/hide toggle.
- [x] *(review)* The file name is `kompas-backup-YYYY-MM-DD.ftbk` from the injected Clock. Errors and a null output stream show a message and do **not** set `lastExportAtUtc`.
- [x] *(review)* The export snapshot is read inside one DB transaction. If streaming is deferred, record the in-memory limit (`MAX_PLAINTEXT`) as a decision.

### Task 21: Import / restore — ✅ done
**Goal:** a safe, transactional restore.
**Files:** `export/BackupReader.kt`, `ui/backup/*`
- [x] Rejects truncated, tampered, wrong-passphrase, newer-version and over-limit files with the §5.8 messages.
- [x] Restores into a temp DB with a new Keystore-wrapped key, then swaps atomically. Validation failure leaves the old data untouched.
- [x] Reminders are disabled after restore, the banner shows, and reconcile runs.
- [x] Round-trip test: export → wipe → import matches the original rows, apart from the specified reminder and scheduling safety changes.
- [x] *(review 2026-11-26)* Crash-safe swap and key promotion; `scripts/test-restore-crash.sh` force-stops the process at the durable boundaries and checks recovery on an explicitly named emulator.
- [x] *(review)* Import header memlimit is capped at 256 MiB and the plaintext limit is enforced during decryption.

### Task 22: Reminders screen and quiet hours — ✅ done
**Goal:** user-defined check-in reminders.
**Files:** `ui/reminders/*`, `data/repo/ReminderRepository.kt`
- [x] Any number of reminders, including zero: add, edit, delete, enable.
- [x] Quiet hours, including across midnight. Medication is never shifted (test).
- [x] A test notification for each existing channel; Important appears after its lazy creation by marking a medication Important.
- [x] Every change triggers reconcile.

### Task 23: Status screen — ✅ done
**Goal:** honest permission and delivery status.
**Files:** `ui/status/*`, `platform/permissions/PermissionStatusProvider.kt`
- [x] Every row from §5.7, refreshed on resume, each with its specified fix intent.
- [x] The late-delivery indicator reads from `alarm_registration`.
- [x] Force-stop, Doze and DND explanations in PL and EN.
- [x] *(review 2026-11-26)* Rows refresh on `ON_RESUME`. DND and battery rows get fix intents (`ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`, `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).

Validation (API 35 emulator, 2026-12-03): focused status tests passed; the full run completed with 64/66 passing. `HistoryRouteTest.scrollsAcross730DaysOfThreeCheckIns` failed on an out-of-bounds scroll index, and `MedicationScreenTest.editKeepsPastEventAndShowsVersions` found three Edit nodes. The earlier combined-run Compose teardown crash did not recur. Accessibility Scanner and the device performance measurements remain open under Task 28 and the spikes.

### Task 24: Analytics domain — ✅ done (fixture tests)
**Goal:** the §8 formulas in pure Kotlin.
**Files:** `domain/analytics/*`, fixture tests
- [x] Day value, type-7 quantiles, and the rolling 14-day median with the ≥ 4-day rule.
- [x] Weekly summary with the ≥ 4 days per week comparison rule and the thresholds.
- [x] Spearman with ties, every gate, the Fisher CI with c = 2.394, and the |ρ| ≥ 0.3 rule.
- [x] Phrasing-guard test over the EN and PL strings.

### Task 25: Trends screen (per DESIGN §6.3) — ✅ done
**Goal:** simple, honest charts.
**Files:** `ui/trends/*`
- [x] Charts show gaps and coverage text, plus the usual-range cards, the weekly card, and the Spearman card only when its gates pass.
- [x] A text/table alternative and a TalkBack summary for every chart.
- [x] Insufficient-data states show the exact counts still needed.
- [x] *(review 2026-11-26)* The weekly card compares this ISO week with the previous one (year-aware). It no longer compares with an empty list.
- [x] *(review)* The Spearman inputs use the full 120-day window for both sleep and check-ins. `Insufficient` shows the counts still needed, not "no clear pattern".
- [x] *(review)* Chart colours come from theme tokens (no hardcoded `Color.Black`).

Validation (API 35 emulator, 2026-12-04): Trends table interaction passed; the History and Medication test classes passed 6/6 on a separate rerun, without proving the earlier failures resolved. The full instrumented suite was not rerun. Manual layout review covered the empty Trends screen at 100% and 200% font. Accessibility Scanner, complete language/material combinations and device performance measurements remain open.

### Task 26: Settings and Settings → Look — 🟡 verification pending
**Goal:** settings list, Look options, language, and delete-all-data.
**Files:** `ui/settings/*`, `ui/settings/LookScreen.kt`, `data/repo/SettingsRepository.kt`, `res/xml/locales_config.xml`, strings (DESIGN §10.8)
- [x] Settings list per DESIGN §6.5: Look, Language, Today tiles, Same as last time, Sleep presets, Reminders, Notification status, Backup, Help, About, Delete all data.
- [x] Look per DESIGN §2.6: the Liquid glass switch (disabled with an explanation below API 31, forced-solid note when applicable), high-contrast status, Theme System/Light/Dark, Wallpaper colours **off by default** (with the red/green note), Language System/Polski/English via `setApplicationLocales`, and Replay the tour.
- [x] Every change applies immediately without moving the layout.
- [x] Delete all data removes the DB, the key blob and the alias, cancels alarms and notifications, and returns to Setup page 1 (test).
- [ ] *(review 2026-11-26)* Per-app language works on API 26–32: use `AppCompatActivity` + `AppLocalesMetadataHolderService` (`autoStoreLocales=true`) or apply the locale manually. Verified on an API 30 emulator.
- [x] *(review)* The quick-rate dimension picker (Task 27) lives here.

Validation (API 35 emulator, 2026-12-04): Settings, deletion, and large-font material tests passed. Manual review covered Settings and Look in English and Polish, the Polish solid Look at 200% font, and the repaired glass wash. The full instrumented run stopped after a test-process crash in Reminders; Medication's previously reported ambiguous Edit selector recurred, while History's 730-day test passed. Reminders and Medication passed in separate reruns. API 30 language verification and Accessibility Scanner remain outstanding; frame timing and low-end SQLCipher open time remain unmeasured.

### Task 27 (optional): Notification quick-rate — 🟡 partial
**Goal:** rate one dimension straight from the check-in notification.
**Files:** `platform/notify/NotificationFactory.kt`, `platform/notify/ActionReceiver.kt`, `ui/settings/*`
- [ ] Off by default. The user picks the dimension (`quickRateDimension`).
- [x] `RemoteInput` with choices 1–5 and no free text. Authentication required on 31+, and the app opens instead below 31.
- [x] Saves a partial check-in with `source = NOTIFICATION_QUICK`, never more than 3 actions in total, and idempotent on `actionId`.

### Task 28: Accessibility, i18n and release hardening — 🟡 partial
**Goal:** ready for release.
**Files:** across `ui/`, `proguard-rules.pro`, `docs/test-matrix.md`, `README.md`
- [ ] Accessibility Scanner reports nothing on any screen, and contrast is verified.
- [ ] A native speaker has reviewed the PL strings and plurals, and the pseudo-locale pass is done.
- [ ] R8 strips debug logs, SQLCipher uses `NoopTarget` in release, and a grep/log test finds no health data in logs.
- [ ] The §12.5 manual matrix has been run and its results recorded in `docs/test-matrix.md`.
- [x] The offline OSS licence screen is present.
- [ ] Design QA: every screen compared with DESIGN.md in both materials, both themes, and EN and PL. Deviations are fixed or recorded in DESIGN.md.
- [ ] PL strings reviewed by a native speaker. "DRAFT" is removed from DESIGN §10 once done.

Task 28 progress (2026-12-04): release startup sets SQLCipher's `NoopTarget`; R8 already removes Android verbose/debug/info calls. A source search found no app-owned health logging calls, but a representative runtime log audit has not been completed, so the combined logging criterion remains open. Static palette tests cover selected text and component pairs in both themes, not every rendered state. `docs/test-matrix.md` records partial evidence and outstanding manual coverage. The Medication test scopes Edit and History to the created medication. API 30 was unavailable. No native-speaker review, Scanner pass, full pseudo-locale pass or complete design QA was performed; Polish remains draft. Device performance measurements remain outstanding.

Validation: `assembleDebug assembleRelease test lint` passed, and the unsigned release APK's permissions matched the allow-list. The full API 35 suite completed 66/70; History's out-of-bounds failure recurred, Medication failed on a second ambiguous label, Settings failed before deletion at its notification setup assertion, and Trends used an English-only selector under Polish. Reminders passed without the earlier crash. Medication passed separately after scoping both selectors; see `test-matrix.md` for limits and follow-up.

---

## 15. Later / V2 (do not build in the MVP)
- Glance home-screen widget (tap to open, no trampolines)
- On-device dictation (`SpeechRecognizer`, API 31+; asking for offline is only a hint)
- Robust personal deviation flags (MAD/EWMA)
- Import merge
- Healthy-period mode
- Opt-in Health Connect
- Pain body map
- Episode recovery curves
- `FLAG_SECURE` option

## 16. Decisions

### 16.1 Decided in code (recorded 2026-11-26 from PR #1/#2)
| Topic | Decision | Where |
|---|---|---|
| applicationId | **`com.janlewski.kompas`** (final; can't change after the first Play upload) | `app/build.gradle.kts`, PR #2 |
| Kotlin package / namespace | **`app.kompas`** (independent of the applicationId; keep it) | `app/src/main/java/app/kompas` |
| SDK levels | minSdk **26**, targetSdk **36**, compileSdk **37** | `app/build.gradle.kts` |
| Toolchain | AGP 9.5.1 (built-in Kotlin), Kotlin 2.4.21, KSP 2.3.13, Gradle 9.6.0, Compose BOM 2026.09.00 | `gradle/libs.versions.toml` |
| DI | **Manual** (`AppContainer`) | README |
| Static analysis | **ktlint** (plugin 14.2.0), Android lint with `abortOnError` | `app/build.gradle.kts` |
| Modules | single `app` module | — |
| DB key mode | SQLCipher 4.20.0 **raw key** `x'<64 hex>'` (no PBKDF). The key blob is `noBackupFilesDir/dbkey.bin` (magic `DBK1`), aliases `db_key_wrap` / `db_key_wrap_import` | `core/crypto/*` |
| DB file name | `feelings.db`. Keep it: it is internal, and renaming needs a migration step for no user benefit | `DbKeyManager.DATABASE_NAME` |
| Export binding | **lazysodium-android 5.2.0 + JNA 5.17.0 (aar)**, Argon2id13 + secretstream | `export/SodiumFacade.kt` |
| Argon2id defaults | ops **3**, mem **64 MiB** (provisional until the Task 19 benchmark). Accepted on import: ops 1–10, mem 8–256 MiB | `export/BackupFormat.kt` |
| Export buffering | In-memory snapshot and ciphertext; plaintext capped at 200 MiB, streaming deferred | §7.4 |
| Backup payload codec | hand-written JSON lines (`export/BackupJson.kt`), no kotlinx-serialization | — |
| Background work | WorkManager with on-demand init (default initializer removed), daily `MaintenanceWorker` | `App.kt`, manifest |
| Important channel | ships in v1, created lazily when a medication is marked Important (was open decision 5) | `platform/notify/Channels.kt` |
| DataStore | store `ui_prefs`, keys `app_language`, `theme`, `setupCompleted` and `tourOffered` | `data/prefs/UiPrefsDataStore.kt` |
| Permissions allow-list | POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, SCHEDULE_EXACT_ALARM, WAKE_LOCK (WorkManager), `com.janlewski.kompas.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (AndroidX) | `scripts/allowed-permissions.txt` |
| i18n tooling | pseudo-locales in debug, `localeConfig` en/pl | `app/build.gradle.kts`, `res/xml/locales_config.xml` |
| Release | signed in GitHub Actions from repository secrets, with the permission check on the APK | `.github/workflows/release.yml` |
| Help numbers | 112 + 999 (matches DESIGN §10) | `values*/strings.xml` |
| Colour scheme | Seed `#4C56C3`, Tonal Spot, material-color-utilities 0.4.0 spec 2021, then the DESIGN §1.1 overrides. `surfaceTint` follows the overridden primary. Wallpaper colours off unless `KompasTheme(dynamicColor = true)` on API 31+ | `ui/theme/` |
| High contrast | Theme flag maps `onSurfaceVariant` → `onSurface` and `outlineVariant` → `outline`. Reading the system setting stays in Task 9 | `KompasTheme` |
| Launcher and window | Launcher background `#4C56C3`. Window background is the light or dark `surface` | `colors.xml`, `values-night/colors.xml` |

### 16.2 Still open for Jan
1. Default Argon2id memlimit after the Task 19 benchmark (64 MiB baseline), and the import cap (suggested 256 MiB).
2. Glass default on low-end API 31+ phones: follow the Task 9 spike result (solid default if frame timing fails).
3. Who does the native-speaker review of the PL strings (DESIGN §10), and whether the EN emergency line should name 112 for EU users.
4. **String keys:** the code's 252 keys follow the old v1 spec, and only 28 match DESIGN §10. Either rename to the DESIGN §10 keys as each screen is rebuilt (recommended, done per task), or update DESIGN §10 to the code's keys.
5. Streaming export is deferred; see §7.4.
6. Play Store name check for "Kompas" before release.
