# Kompas — code review and progress map (2026-11-26)

> Historical review: the findings and progress map below describe the 2026-11-26 snapshot, not current main. For current Task 28 evidence and remaining release checks, see IMPLEMENTATION §14 and `test-matrix.md`. On 2026-12-04 SQLCipher release logging was explicitly switched to `NoopTarget`; the runtime health-data log audit remains open.

**Repo:** https://github.com/janlewski/Kompas (public), branch `main`, reviewed read-only at commit `bc91a14` (2026-11-26 22:00 CET).
**History:** `f588758` initial commit (LICENSE, 2026-11-10) → `85e5d43` "feat: add Kompas, an on-device journal (#1)" (77 files, +8465, 2026-11-26 21:37 CET) → `bc91a14` "chore: set the application id to com.janlewski.kompas (#2)".
**Build:** **not verified.** The review box has no JDK or Android SDK, and the project needs AGP 9.5.1, Gradle 9.6.0 and compileSdk 37. CI (`.github/workflows/ci.yml`) runs `testDebugUnitTest`, `lint`, `checkBannedDependencies` and the permission check, so check the latest Actions run on GitHub.
**Scope:** all 43 Kotlin files under `app/src/main/java/app/kompas`, the manifest, Gradle files, resources, scripts, both workflows, and the only test file `app/src/test/java/app/kompas/CoreRulesTest.kt`. All paths below are relative to `app/src/main/java/app/kompas/` unless they start with `app/`, `scripts/` or `.github/`.

---

## 1. Summary

One large PR built a **working vertical slice of almost the whole v1 spec (pre-DESIGN)**: encrypted Room + SQLCipher + Keystore, the full v1 schema, check-in/sleep/medication domains, the alarm planner and reconcile, notifications with actions, the `.ftbk` export format and restore engine, and the analytics maths. Most of it is unit-tested on the JVM. The guardrails (no network, no backup, banned dependencies, permission allow-list in CI) are solid.

What is missing is mostly the **DESIGN.md layer**. There are no Kompas tokens, no glass/solid materials, no 3-page setup and no spotlight tour. The UI is a single 787-line `ui/KompasApp.kt` of functional placeholder screens. There is also **no instrumented test at all**.

The review found **4 critical bugs**. Two are data-loss paths around the DB key. One makes notification actions get dropped, and the app crash, when the process starts cold. One will crash medication edits as soon as the UI calls them. Fix these before building more UI on top (see the new fix-up tasks 5a, 6a, 17a and 18a in IMPLEMENTATION.md §14).

## 2. Hard rules check

| Rule | Result | Evidence |
|---|---|---|
| No INTERNET / network libraries | **Pass** | `app/src/main/AndroidManifest.xml` removes INTERNET, ACCESS_NETWORK_STATE and FOREGROUND_SERVICE(_DATA_SYNC) with `tools:node="remove"`. `checkBannedDependencies` in `app/build.gradle.kts` is wired into `check`. There is no okhttp, retrofit or ktor in the catalog. |
| No analytics / crash SDKs | **Pass** | Same banned-dependency task (firebase, gms, sentry, crashlytics, ads). None are in the catalog. |
| `allowBackup=false` + exclude-all rules | **Pass** | Manifest, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`. |
| Permission allow-list enforced in CI | **Pass** | `scripts/check-permissions.sh` and `scripts/allowed-permissions.txt` (POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, SCHEDULE_EXACT_ALARM, WAKE_LOCK, DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION). Run by `ci.yml` and `release.yml`. |
| Strings in PL + EN resources | **Pass, with a deviation** | 252 keys in both `values/strings.xml` and `values-pl/strings.xml`, with exact parity. No hardcoded `Text("…")`. Lint `MissingTranslation` and `HardcodedText` are errors. **But** only 28 of about 217 DESIGN §10 keys exist: the strings follow the old v1 spec, not DESIGN §10. |
| No red/green scales | **Pass, with a risk** | No judgement colours anywhere. However, `ui/theme/Theme.kt:23-24` turns dynamic colour **on** by default on API 31+, so a red or green wallpaper accent can appear. DESIGN §1 says off by default. |
| Controls always solid | **N/A (pass)** | No glass exists yet. |
| No InterTune (GPL-3.0) code | **Pass** | No glass or blur code, no GPL headers, no matching identifiers. |
| No health data in logs | **Pass** | There are no `Log.*` calls. `proguard-rules.pro` strips `Log.v/d/i`. WorkManager logs at ERROR level (`App.kt:18`). A SQLCipher log target is not configured yet (Task 28). |
| Exported components | **Pass** | Only `MainActivity` (launcher) and `RescheduleReceiver` (needed for the system broadcasts) are exported. `AlarmReceiver`, `ActionReceiver` and `DoseConfirmActivity` are not exported. |
| PendingIntent flags | **Pass** | Every PendingIntent is `FLAG_IMMUTABLE`, except the quick-rate RemoteInput one, which is `FLAG_MUTABLE` on an explicit component, as required (`platform/notify/NotificationFactory.kt:214-219`). |
| Keystore / SQLCipher | **Pass, with critical bugs** | AES-256-GCM Keystore key with a random IV (`core/crypto/KeystoreKeyWrapper.kt:50-64`). A 32-byte random key stored in `noBackupFilesDir`, a raw `x'…'` key, and key bytes zeroed after use (`data/db/DatabaseFactory.kt:14-20`, `57-79`). See C1 and C2 for the failure paths. |

## 3. Findings

### Critical

**C1 — Any DB open error is shown as "key lost", and one tap wipes everything.**
- `data/db/DatabaseFactory.kt:38-41` catches *every* exception from opening or reading the DB. When the DB file exists, it returns `AppError.KeyLost`, even for disk-full, a migration error, a locked DB or a transient I/O error.
- `ui/KompasApp.kt:141-149` then shows a "Start over" button for both `KeyLost` and `DbOpenFailed`. One tap runs `AppContainer.deleteAll()` (`AppContainer.kt:102-122`), which deletes the DB, the key blob and the Keystore aliases. There is no confirmation and no retry.
- **Fix:**
  - Return `KeyLost` only when the key can't be unwrapped, or when SQLCipher reports "file is not a database" for a key that *was* unwrapped.
  - Map everything else to `DbOpenFailed` and show a **Retry** button.
  - Put "Start over" behind the same typed confirmation Settings uses (`delete_word`), and never offer it for `DbOpenFailed`.

**C2 — The key file write is not atomic, so a crash can lose the key permanently.**
- `core/crypto/DbKeyManager.kt:107-115` (`writeAtomically`) **deletes** the existing `dbkey.bin` before renaming `.tmp` over it. If the process dies between those two steps, the next start sees "key file missing + DB present" (`DbKeyManager.kt:28-31`) and returns `KeyLost`. Combined with C1, that loses all data.
- `.tmp` is never recovered, and there is no `fsync`.
- The restore path has the same pattern. `export/BackupService.kt:126-138` (`swapIn`) deletes the live DB before the rename, and re-wrapping the imported key is left to a caller that doesn't exist yet. A crash between the swap and the key write leaves a DB that no stored key opens.
- **Fix:**
  - Use `android.util.AtomicFile` (or write the tmp file, `fd.sync()`, then `renameTo` over the target, which is atomic on ext4/f2fs). Recover `dbkey.bin.tmp` on start.
  - For restore, follow §7.5:
    1. Wrap the new key under `IMPORT_ALIAS` and write a `restore.pending` marker *before* the swap.
    2. Swap with rename-over.
    3. Promote the key and delete the marker.
    4. On start, finish or roll back a pending restore.

**C3 — Notification actions are dropped, and alarms can crash the app, when the process starts cold.**
- `App.onCreate` → `AppContainer.start()` opens the DB **asynchronously** (`AppContainer.kt:78-93`).
- **ActionReceiver:** `platform/notify/ActionReceiver.kt:35` returns early when `!container.isReady()`. A Taken, Skipped or Snooze tap that starts the process is silently lost, and the notification stays.
- **RescheduleReceiver:** `platform/alarms/AlarmReceiver.kt:30` does the same.
- **AlarmReceiver:** `platform/alarms/AlarmReceiver.kt:16` → `AlarmScheduler.onFired` → `alarms.find()` → `DatabaseHolder.require()` (`data/db/DatabaseHolder.kt:32-34`). This throws `DbUnavailableException` if the receiver's coroutine takes the mutex before `open()` has run. The exception is uncaught in `appScope` (`AppContainer.kt:52`, `SupervisorJob` with no handler), so **the process crashes and the reminder is lost**.
- **DoseConfirmActivity:** `ui/confirm/DoseConfirmActivity.kt:49` (the API < 31 path) has the same `require()` problem.
- **Fix:**
  - Every entry point (receivers, worker, confirm activity, `MainActivity`) should call `container.ensureOpen()`, which awaits under the mutex. Proceed only on `Ok`.
  - Add a `CoroutineExceptionHandler` to `appScope`.
  - Add an instrumented test: kill the process, deliver the action broadcast, and assert one `dose_event` exists.

**C4 — `@Insert(REPLACE)` on parent rows breaks foreign keys, so medication edits will crash.**
- `data/db/dao/Daos.kt:97-98` (`MedicationDao.upsert`, REPLACE) is called by `MedicationRepository.saveMedication` (`data/repo/Repositories.kt:95-107`) for **every** save, including `SaveScheduleUseCase.replaceVersion` and `stop` (`domain/medication/RecordDoseUseCase.kt:112-137`).
- SQLite's REPLACE *deletes* the existing `medication` row first. `schedule_version.medicationId` has `onDelete = RESTRICT` (`data/db/entities/Entities.kt:113-118`), so an edit or stop of a medication that has versions throws `SQLiteConstraintException`.
- It is latent only because the UI can't edit medications yet. Unit tests use fakes, so they don't catch it.
- The same pattern exists on two other tables:
  - `CheckInDao.upsert` (`Daos.kt:25-26`) cascade-deletes tags on every edit. It works only because `replace()` re-inserts them.
  - `upsertOccurrence` (`Daos.kt:127-128`) would hit RESTRICT for any occurrence that has events. `Repositories.kt:153` filters those out today.
- **Fix:** use Room `@Upsert` (or `@Update` + `@Insert(ABORT)`) for `medication`, `check_in`, `dose_occurrence`, `app_settings` and `quiet_hours`. Add Room DAO tests (instrumented or Robolectric) for "edit a medication with existing versions and events".

### Important

**I1 — `POST_NOTIFICATIONS` is never requested.**
- There is no `RequestPermission` anywhere in the code. On API 33+, every reminder and dose notification is silently blocked until the user finds Status → Notifications.
- This belongs in Setup page 3 (DESIGN §4.3, Task 11). Until then, the Reminders screen should request it.

**I2 — When medication names are hidden (the default), dose notifications have no Taken / Skipped.**
- `platform/notify/NotificationFactory.kt:100-108` adds the dose actions only when `showNames && medication != null`.
- `showMedNamesInNotifications` defaults to 0 (`data/db/AppDatabase.kt:96`), so out of the box only Snooze exists.
- Spec §6.3: privacy hides the *name*, not the actions.

**I3 — `reconcile()` is not serialized.**
- `platform/alarms/AlarmScheduler.kt:40-133` runs concurrently from start, fire, snooze, the UI and the receivers.
- `nextRequestCode()` is read-then-write (`data/repo/Repositories.kt:218`, `Daos.kt:220-221`), so two runs can pick the same request code. Then:
  - `AlarmDao.upsert` (REPLACE on a unique `requestCode`, `Daos.kt:211-212`) silently deletes the other row.
  - `FLAG_UPDATE_CURRENT` (`AlarmScheduler.kt:114`) re-points the earlier alarm's PendingIntent to the new registration.
- **Fix:** add a `Mutex` around `reconcile`/`onFired`, and allocate request codes inside it, ideally in one DB transaction.

**I4 — The check-in "already fired" key uses the trigger date, not the reminder date.**
- `AlarmScheduler.kt:60-63` builds `CHECK_IN|id|<trigger date>`, but the planner keys on the reminder's date (`domain/reminders/ReminderPlanner.kt:194`).
- With quiet hours set to DEFER_TO_END, a 23:00 reminder fires the next morning, and that day's own reminder is then treated as already fired. Every other day is lost.
- **Fix:** store the reminder date in the alarm payload.

**I5 — The Undo snackbar never times out, and the form isn't reset.**
- `ui/KompasApp.kt:420` calls `showSnackbar(saved, undo)`. With an action label, M3 defaults to `SnackbarDuration.Indefinite`, so the snackbar stays until tapped.
- The form reset (`KompasApp.kt:425-427`) waits for it, and Save stays enabled, so a second tap saves a duplicate.
- Undo after 5 s silently does nothing (`domain/checkin/CheckInRules.kt:121-122`).
- Undo removes the check-in but not the sleep record saved in the same tap (`KompasApp.kt:399-403`).
- **Fix (DESIGN §3.6):** a 5 s duration, reset immediately, keep the draft for exact restore, and undo both records.

**I6 — Backup passphrase fields are plain text, and export has no error handling.**
- `ui/KompasApp.kt:714-715`: no `PasswordVisualTransformation`, no `KeyboardType.Password`, and no `autoCorrect = false`. The passphrase is visible, and the keyboard can learn it.
- `KompasApp.kt:701-710`:
  - An exception crashes the screen.
  - A null `openOutputStream` still records a successful export and sets `lastExportAtUtc`.
- The file name is `feelings-backup-…` (`KompasApp.kt:721`). The spec says `kompas-backup-YYYY-MM-DD.ftbk`.
- `exportBytes()` doesn't run in a transaction (`export/BackupService.kt:37-53`), so the snapshot can be inconsistent.
- The whole plaintext is held in memory. The spec said streaming; acceptable for v1 if recorded.

**I7 — Per-app language probably doesn't apply below API 33 (implementation updated; API 30 verification pending).**
- `MainActivity` is a `ComponentActivity` (`MainActivity.kt:15`) that calls `AppCompatDelegate.setApplicationLocales` (`MainActivity.kt:31-33`).
- The manifest has no `AppLocalesMetadataHolderService` with `autoStoreLocales`.
- On API 26–32, AppCompat applies and persists app locales only for `AppCompatActivity` with that service. Verify on an API 30 emulator, then either switch to `AppCompatActivity` and add the service, or apply the locale yourself.
- Task 26 switches to `AppCompatActivity` and registers automatic locale storage. API 35 was checked; API 30 was not available for verification.

**I8 — The Trends logic was wrong (resolved in Task 25).**
- `ui/KompasApp.kt:512` compares this week with `emptyList()`, so the weekly card is always "not enough data".
- The week filter (`KompasApp.kt:511`) ignores the year.
- The Spearman card can never appear: check-ins load only 28 days (`KompasApp.kt:497-499`), so there are at most 28 pairs, and the gate needs 30 (`KompasApp.kt:524`).
- `Insufficient` is shown as "no clear pattern" (`KompasApp.kt:536`) instead of the counts still needed.
- The chart dots are hardcoded `Color.Black` (`KompasApp.kt:554`), which is invisible in the dark theme.

**I9 — The UI ignores DESIGN.md.**
- `ui/theme/Theme.kt` uses default M3 schemes with dynamic colour forced on, and has no Kompas tokens. The launcher background is teal `#1F4E46` (`app/src/main/res/values/colors.xml:3`).
- `RatingRow` (`ui/components/Inputs.kt:32-57`) has **no visible selected state**, only semantics. Sighted users can't see what they picked.
- The bottom nav uses the Home icon for 3 of the 4 tabs (`KompasApp.kt:190-194`).
- Sub-screens keep the bottom nav and have no back arrow (`KompasApp.kt:178-212`).
- Onboarding is the old 5-step flow (`KompasApp.kt:221-267`). Its Help button sets `step = 8`, which shows the battery page (`KompasApp.kt:234`, `253`).
- These become Tasks 3, 8, 10 and 11 as written. They are not separate fix-ups.

**I10 — Architecture and state.**
- All screens are in one file with state in `remember {}`. There are no ViewModels and no `rememberSaveable`, so the Today form is lost on rotation, on a language change, or when the process dies.
- Repositories are called straight from composables. `HomeScreen` reads `clock`/`zone` once per composition, so the date goes stale after midnight.
- Split by feature (`ui/today`, `ui/history`, …) with a small state holder per screen as Tasks 8 and 10 land.

**I11 — Test coverage.**
- `CoreRulesTest.kt` has 11 JVM tests: the DST gap and overlap, quiet hours across midnight, check-in boundaries, the occurrence generator, the dose outcome, analytics fixtures, the backup header with a fake cipher, the raw-key shape, and the phrasing guard.
- There are **no androidTest sources**, even though `room-testing`, espresso and compose-ui-test are declared. Missing coverage:
  - SQLCipher open with a wrong key
  - DAO uniqueness and foreign keys (would have caught C4)
  - Receivers on a cold process (C3)
  - Reboot
  - Exact alarms denied
  - Export → wipe → import round trip
  - Compose UI
- CI runs unit tests only. Add an emulator job (API 26 and 35) for `connectedDebugAndroidTest` once the first instrumented tests exist.

### Nice-to-have

- **N1** — `domain/reminders/QuietHoursPolicy.kt:294-304`: the morning part of a window is counted as quiet when *today* is in the day mask, even if the window started on a day that isn't. The mirror case is handled.
- **N2** — `alarm_registration` grows without limit, by up to 16 rows per reconcile. `reconcile` reads `all()` each time (`AlarmScheduler.kt:56`). `platform/work/MaintenanceWorker.kt:15-22` could prune FIRED/CANCELLED rows older than 14 days.
- **N3** — The injected `Clock` is bypassed in `Repositories.kt:105` (`LocalDate.now()`, `ZoneId.systemDefault()`), `KompasApp.kt:600` and `KompasApp.kt:721`.
- **N4** — `RescheduleReceiver` (manifest line 65-75) is exported, as it must be. Check `intent.action` against the five expected actions before reconciling, so explicit intents from other apps are ignored. Harmless today, but cheap to add.
- **N5** — `export/BackupFormat.kt:42-43` accepts a memlimit up to 512 MiB from the file header, so a crafted file can OOM a low-end phone during import. Cap it at 256 MiB, or at the device's `memoryClass`. The plaintext size limit is checked only after full decryption (`BackupFormat.kt:202`). Count bytes during `pull` instead.
- **N6** — Today always shows "No check-in yet" (`KompasApp.kt:338`). The same-as-last banner prints a raw `LocalTime.toString()` (`KompasApp.kt:331`) instead of a localised `HH:mm`.
- **N7** — The SQLCipher passphrase is also built as a Kotlin `String` (`core/crypto/SqlCipherKeys.kt:10-13`), which can't be wiped. Build the hex straight into a `ByteArray`.
- **N8** — All channels share one description (`platform/notify/Channels.kt:32`). DESIGN §10 has one per channel.
- **N9 (resolved in Task 23)** — Status refreshes on `ON_RESUME`; DND and battery rows open their system settings.
- **N10** — There is no `docs/spikes/` folder, and the spike results are missing. Tasks 5, 9 and 19 need their write-ups.

## 4. Progress map (28 tasks)

Legend: ✅ done · 🟡 partial · ⬜ not started. "Met" and "unmet" refer to the acceptance boxes in IMPLEMENTATION.md §14. Nothing was verified by building.

| # | Task | Status | Met | Unmet / notes |
|---|---|---|---|---|
| 1 | Project skeleton | ✅ (unverified build) | minSdk 26 / target 36 / compile 37, pinned catalog; edge-to-edge; manual DI in README; lint errors + ktlint | `assembleDebug test lint` not run here |
| 2 | No-network guardrails | ✅ | removals, allowBackup, exclude-all rules, CI allow-list, banned-deps task | "add INTERNET and see CI fail" not evidenced |
| 3 | Design system | ⬜ | — | `Theme.kt` uses default schemes, dynamic colour on by default, no tokens or components, no contrast test |
| 4 | Time and ID core | ✅ | injectable Clock/ZoneProvider, resolver, Warsaw DST + midnight quiet-hours tests | a few call sites bypass Clock (N3) |
| 5 | SPIKE SQLCipher | 🟡 | loadLibrary + `SupportOpenHelperFactory`, Keystore-wrapped 32-byte key in `noBackupFilesDir`, raw-key decision (README) | no instrumented test, no open-time measurement, no 16 KB check, no `docs/spikes/sqlcipher.md`; C1, C2 |
| 6 | Full schema v1 | 🟡 | all entities, indices, FKs, seed callback, `exportSchema` + `1.json`, typed `KeyLost` | no DAO tests; C4 |
| 7 | Check-in & sleep domain | ✅ | validation + provenance, sleep upsert per wakeDate with warnings, undo ≤ 5 s, boundary tests | UI side of undo broken (I5) |
| 8 | App shell | 🟡 | NavHost, 4 tabs with labels, overflow menu | wrong icons, bottom nav on sub-screens, no back arrow, no `KompasSurface`, no UI tests |
| 9 | Glass / solid | ⬜ | — | — |
| 10 | Today screen | 🟡 | sleep chips + same-as-yesterday, 3 rating rows, notes + pain, Save disabled until input, Undo, hidden tiles via mask | no selected state, no header echo, no tags, no "Other" sheet, no fixed save bar, Undo doesn't restore, no tests; I5, I10 |
| 11 | Setup flow | 🟡 (legacy) | an onboarding exists (ack, age band, steps) | old 5-step flow, no 600 ms guard, no permission request (I1), Help bug, key `onboarding_completed` instead of `setupCompleted` |
| 12 | Spotlight tour | ⬜ | — | — |
| 13 | History | 🟡 | 30-day text list of sleep + check-ins | no day groups, doses, filters, edit/delete or tests |
| 14 | Medication domain | 🟡 | versions, occurrence generator (gap/overlap, STOPPED), cancel/regenerate in a transaction, idempotent `RecordDoseUseCase`, supersede resolver | C4 breaks edit/stop; PRN/archive not wired; no DAO tests |
| 15 | Medication screens | 🟡 | add with name + dose + disclaimer | fixed 08:00 daily, no today rows, edit, history or PRN |
| 16 | Channels & factory | 🟡 | 4 channels, Important lazily, PRIVATE + public version, local-only, CATEGORY_REMINDER, group summary | I2; no test on extras |
| 17 | Alarms & reconcile | 🟡 | generation, horizon 16, exact vs `setWindow` 10 min, fallback, receivers for all 5 broadcasts, stale-generation ignore | C3, I3, I4; no instrumented tests |
| 18 | Notification actions | 🟡 | UUID `actionId` per PendingIntent, unique index, auth on 31+, confirm activity < 31, `goAsync`, SNOOZED event | C3; confirm activity doesn't cancel the notification; no double-delivery test |
| 19 | SPIKE export crypto | 🟡 | lazysodium Argon2id + secretstream facade; fake-cipher round-trip test | no device test, vector, KDF benchmark or write-up |
| 20 | Export | 🟡 | header §7.2 as first-chunk AD, TAG_FINAL, fresh salt, manifest counts + SHA-256, SAF, header/limit tests | I6; not streaming |
| 21 | Import / restore | 🟡 (engine only) | rejects truncated/tampered/newer/over-limit; temp DB restore + FK check; reminders paused | no UI, swap not crash-safe (C2), new key not wired, no round-trip test |
| 22 | Reminders & quiet hours | 🟡 | add reminder (fixed 09:00), quiet toggle, reconcile on change, test notification | no edit/delete/time pickers, no quiet window editor, 1 channel tested |
| 23 | Status screen | ✅ | status, delivery details, resume refresh and system settings actions | N9 resolved |
| 24 | Analytics domain | ✅ (fixtures) | type-7, day value, rolling median, weekly ≥ 4 days, Spearman gates + Fisher c = 2.394 + abs(ρ) ≥ 0.3, phrasing guard | — |
| 25 | Trends screen | ✅ | period charts, coverage, comparisons and accessible tables | I8 resolved |
| 26 | Settings & Look | 🟡 | Settings, Look, typed deletion, tiles, presets and quick-rate picker implemented | API 30 per-app language verification remains outstanding; I7 |
| 27 | Quick-rate (optional) | 🟡 | RemoteInput 1–5, auth, < 31 opens the app, `NOTIFICATION_QUICK`, idempotent via `existingId = actionId` | no settings control to turn it on |
| 28 | Hardening | 🟡 | R8 strips logs, offline licences, pseudo-locales, release workflow | Scanner pass, native PL review, SQLCipher log target, test matrix, design QA |

Totals: **5 done, 20 partial, 3 not started** (3, 9, 12).

## 5. Decisions detected in code (now recorded in IMPLEMENTATION.md §16)

- `applicationId` **`com.janlewski.kompas`** (PR #2). Kotlin package and namespace **`app.kompas`**.
- minSdk **26**, targetSdk **36**, compileSdk **37**. AGP 9.5.1 with built-in Kotlin, Kotlin 2.4.21, KSP 2.3.13, Gradle 9.6.0.
- **Manual DI** (`AppContainer`). **ktlint** rather than detekt. Single app module.
- DB: SQLCipher 4.20.0 with a **raw `x'…'` key**, no PBKDF. The file name stays `feelings.db`, the key blob is `noBackupFilesDir/dbkey.bin`, and the aliases are `db_key_wrap` / `db_key_wrap_import`.
- Export: **lazysodium-android 5.2.0 + JNA 5.17.0 (aar)**, Argon2id **ops 3 / 64 MiB** (provisional until the benchmark). Hand-written JSON codec (`export/BackupJson.kt`), no kotlinx-serialization.
- WorkManager with on-demand init (initializer removed) and a daily `MaintenanceWorker`.
- The Important medication channel is created lazily when a medication is marked Important (open decision 5 → yes).
- DataStore keys are `app_language`, `theme` and `onboarding_completed`. Setup (Task 11) migrates these to the spec names.
- Pseudo-locales in debug. The release is signed in GitHub Actions from repository secrets.
- Help numbers: 112 + 999, matching DESIGN §10.

## 6. Recommended next 3 Cursor tasks

1. **Task 5a — DB open and key safety** (C1, C2). Then **Task 6a — `@Upsert` and DAO tests** (C4). These can share a PR.
2. **Task 17a — Scheduler entry points and concurrency** (C3, I3, I4, N2, N4).
3. **Task 18a — Notification action and permission fixes** (I1, I2, the confirm-activity fixes).

After that, go back to the design track: Task 3 → 8 → 9 → 10 → 11 → 12. Fold I5–I10 into those tasks as their new checkboxes describe.
