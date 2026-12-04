# Release test matrix

Task 28 evidence, 2026-12-04. This is a record of coverage, not a release sign-off. The required matrix and applicable API columns are in IMPLEMENTATION §12.5; an unlisted combination has not been run here. The only available AVD is Medium_Phone_API_35 (Android 15). No phone was targeted.

| §12.5 area | Result and remaining coverage |
|---|---|
| Setup and notification permission | Automated setup/denial coverage exists on API 35; the manual deny/grant/permanently-deny matrix on API 33–36 is outstanding. |
| Check-in reminder, screen off ≥1 hour | Not run on any required API. |
| Medication exact/approximate; same-minute alerts; DND bypass | Manual matrix not run on any required API. Automated scheduler and notification tests do not establish delivery or DND behavior. |
| Reboot, first unlock and force-stop | Manual matrix not run. Automated receiver coverage is not a substitute for a device reboot. |
| Warsaw/London and DST changes | Manual device matrix not run. Unit tests cover time rules and Warsaw transitions. |
| Lock-screen actions and unlock | Manual matrix not run. |
| Export, clear data and import; invalid imports | Automated backup and restore tests exist; the full manual matrix remains outstanding. |
| TalkBack, 200% font, dark mode | No full TalkBack or Scanner pass. Targeted Compose tests exercise selected large-font layouts; palette tests cover selected static colour pairs. Neither establishes whole-app accessibility. |
| Full PL and EN pass | Not run across the required APIs. PR #18 recorded manual Settings/Look review in EN and PL on API 35, including Polish solid Look at 200%; this is not a full pass. Native-speaker review and pseudo-locale pass remain outstanding. |
| Release APK permissions | Local unsigned release APK checked against `scripts/allowed-permissions.txt`; passed. CI coverage across release builds remains separate. |
| Aggressive OEM battery management | Not run; no Samsung or Xiaomi device tested. |

Design QA across every screen, both materials, themes and languages remains outstanding. Glass frame timings and low-end SQLCipher open time remain unmeasured. API 30 per-app language remains unverified; no API 30 AVD was installed for this task.

## Instrumented run

On `emulator-5554` (API 35), the complete suite finished with 66/70 passing. `HistoryRouteTest.scrollsAcross730DaysOfThreeCheckIns` again attempted index 29 while the list had one item. The Medication edit passed its scoped Edit action but failed on an unscoped History label; both selectors are now scoped, and that test passed in a separate rerun. The Settings delete test failed at its initial active-notification assertion, before deletion, including in a separate rerun. Trends failed because its test used English text while the emulator was in Polish; the locale-aware version passed separately. Both Reminders tests passed in this run and the prior process crash did not recur. Separate reruns cannot establish a clean full suite.
