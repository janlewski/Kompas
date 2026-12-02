package app.kompas.ui.history

import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.R
import app.kompas.domain.checkin.CheckInDraft
import app.kompas.domain.checkin.CheckInRules
import app.kompas.domain.model.CheckInSource
import app.kompas.domain.model.ThemePref
import app.kompas.ui.theme.KompasTheme
import app.kompas.ui.today.TodayTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HistoryRouteTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container get() = (context.applicationContext as App).container
    private val id = UUID.randomUUID().toString()
    private val note = "history-test-$id"

    @Before fun seed() =
        runBlocking {
            container.ensureOpen()
            val now = container.clock.instant()
            val draft =
                CheckInDraft(
                    now,
                    container.zones.zoneId(),
                    2,
                    true,
                    null,
                    false,
                    null,
                    false,
                    note,
                    null,
                    emptyList(),
                    null,
                    CheckInSource.APP,
                    null,
                )
            container.checkIns.upsert(CheckInRules.assemble(draft, id, now))
        }

    @After fun cleanup() {
        runBlocking { container.checkIns.delete(id) }
    }

    @Test fun filterEditAndDeleteARealCheckIn() {
        compose.setContent { KompasTheme(theme = ThemePref.LIGHT) { HistoryRoute(container) } }
        compose.waitUntil(15000) { compose.onAllNodesWithText(note).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(context.getString(R.string.filter_checkins)).performClick()
        compose.onNodeWithText(note).assertIsDisplayed().performClick()
        compose.onNodeWithTag(TodayTags.SCREEN).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.rating("stress", 4)).performClick()
        compose.onNodeWithTag(TodayTags.SAVE).performClick()
        compose.waitUntil(15000) { runBlocking { container.checkIns.find(id)?.stress == 4 } }
        assertEquals(4, runBlocking { container.checkIns.find(id)?.stress })
        compose.waitUntil(15000) { compose.onAllNodesWithText(note).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(note).performClick()
        compose.onNodeWithTag("history-delete-entry").performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.history_delete_checkin_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_cancel)).performClick()
        assertEquals(4, runBlocking { container.checkIns.find(id)?.stress })
        compose.onNodeWithTag("history-delete-entry").performScrollTo().performClick()
        compose.onNodeWithTag("history-confirm-delete").performClick()
        compose.waitUntil(15000) { runBlocking { container.checkIns.find(id) == null } }
    }

    @Test fun sleepCanBeEditedAndDeleted() {
        val zone = container.zones.zoneId()
        val date =
            runBlocking {
                (0L..10000L)
                    .map {
                        java.time.LocalDate
                            .of(1990, 1, 1)
                            .plusDays(it)
                    }.first { container.sleep.find(it) == null }
            }
        val sleepId = "sleep-$id"
        runBlocking {
            container.sleep.upsert(
                app.kompas.domain.model.SleepRecord(
                    sleepId,
                    date,
                    420,
                    source = app.kompas.domain.model.SleepSource.MANUAL,
                    zoneId = zone,
                    recordedAtUtc = container.clock.instant(),
                    updatedAtUtc = null,
                ),
            )
        }
        try {
            compose.setContent { KompasTheme(theme = ThemePref.LIGHT) { HistoryRoute(container) } }
            compose.onNodeWithText(context.getString(R.string.filter_sleep)).performClick()
            val row = "history-row-sleep:$sleepId"
            compose.waitUntil(15000) { compose.onAllNodesWithTag(row).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(row).performClick()
            compose.onNodeWithTag(TodayTags.preset(480)).performClick()
            compose.onNodeWithTag(TodayTags.SAVE).performClick()
            compose.waitUntil(15000) { runBlocking { container.sleep.find(date)?.durationMinutes == 480 } }
            compose.waitUntil(15000) { compose.onAllNodesWithTag(row).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(row).performClick()
            compose.onNodeWithTag("history-delete-entry").performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.history_delete_sleep_title)).assertIsDisplayed()
            compose.onNodeWithTag("history-confirm-delete").performClick()
            compose.waitUntil(15000) { runBlocking { container.sleep.find(date) == null } }
        } finally {
            runBlocking { container.sleep.delete(sleepId) }
        }
    }

    @Test fun doseCanBeRecordedCorrectedAndDeleted() {
        val medId = "med-$id"
        val versionId = "version-$id"
        val occurrenceId = "occ-$id"
        val name = "History medication $id"
        val now = container.clock.instant()
        val zone = container.zones.zoneId()
        val at = now.minusSeconds(60).atZone(zone)
        runBlocking {
            val db = container.database.require()
            db.withTransaction {
            val dao = db.medicationDao()
            dao.upsert(
                app.kompas.data.db.entities
                    .MedicationEntity(medId, name, null, null, now.toEpochMilli(), null),
            )
            dao.insertVersion(
                app.kompas.data.db.entities.ScheduleVersionEntity(
                    versionId,
                    medId,
                    1,
                    at.toLocalDate().toString(),
                    app.kompas.domain.model.ScheduleKind.SCHEDULED,
                    null,
                    null,
                    127,
                    app.kompas.domain.model.ZonePolicy.FOLLOW_DEVICE,
                    null,
                    app.kompas.domain.model.MedImportance.STANDARD,
                    null,
                    now.toEpochMilli(),
                ),
            )
            dao.upsertOccurrence(
                app.kompas.data.db.entities.DoseOccurrenceEntity(
                    occurrenceId,
                    medId,
                    versionId,
                    at.toLocalDate().toString(),
                    at.toLocalTime().toString(),
                    zone.id,
                    at.toInstant().toEpochMilli(),
                    app.kompas.core.time.DstResolution.NORMAL,
                    null,
                    null,
                    app.kompas.domain.model.DoseOccurrenceState.PLANNED,
                ),
            )
            dao.insertEvent(app.kompas.data.db.entities.DoseEventEntity(
                "snooze-$id", "snooze-action-$id", occurrenceId, medId,
                app.kompas.domain.model.DoseStatus.SNOOZED, null, now.toEpochMilli(), zone.id,
                null, null, null, app.kompas.domain.model.DoseSource.APP, null,
            ))
            }
        }
        try {
            compose.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                    KompasTheme(theme = ThemePref.LIGHT) { HistoryRoute(container) }
                }
            }
            compose.onNodeWithText(context.getString(R.string.filter_medication)).performClick()
            val row = "history-row-occurrence:$occurrenceId"
            compose.waitUntil(15000) { compose.onAllNodesWithTag(row).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(row).assertTextContains(context.getString(R.string.outcome_none))
            compose.onNodeWithTag(row).performClick()
            compose.onAllNodesWithText(name).assertCountEquals(2)
            compose.onNodeWithText(context.getString(R.string.history_current_status, context.getString(R.string.outcome_none))).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("history-dose-delete").assertDoesNotExist()
            compose.onNodeWithTag("history-dose-save").performScrollTo().assertIsNotEnabled()
            compose.onNodeWithTag("history-dose-status-SKIPPED").performScrollTo().assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
            compose.onNodeWithTag("history-dose-save").performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.eventsFor(listOf(occurrenceId)).count { it.status != app.kompas.domain.model.DoseStatus.SNOOZED } == 1 } }
            compose.waitUntil(15000) {
                runCatching {
                    compose.onNodeWithTag(row).assertTextContains(context.getString(R.string.outcome_skipped))
                    true
                }.getOrDefault(false)
            }
            compose.onNodeWithTag(row).performClick()
            compose.onNodeWithTag("history-dose-status-SKIPPED").assertIsSelected()
            compose.onNodeWithTag("history-dose-status-UNKNOWN").performScrollTo().performClick().assertIsSelected()
            compose.onNodeWithTag("history-dose-save").performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.eventsFor(listOf(occurrenceId)).count { it.status != app.kompas.domain.model.DoseStatus.SNOOZED } == 2 } }
            val events = runBlocking { container.medications.eventsFor(listOf(occurrenceId)) }
            assertEquals(
                events.single { it.status == app.kompas.domain.model.DoseStatus.SKIPPED }.id,
                events.single { it.status == app.kompas.domain.model.DoseStatus.UNKNOWN }.supersedesEventId,
            )
            compose.waitUntil(15000) {
                runCatching {
                    compose.onNodeWithTag(row).assertTextContains(context.getString(R.string.outcome_unknown))
                    true
                }.getOrDefault(false)
            }
            compose.onNodeWithTag(row).performClick()
            compose.onNodeWithTag("history-dose-status-TAKEN").performScrollTo().performClick()
            compose.onNodeWithTag("history-dose-save").performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.history_time_taken)).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.action_back)).performScrollTo().performClick()
            compose.onNodeWithTag("history-dose-status-TAKEN").performScrollTo().assertIsSelected()
            assertEquals(2, runBlocking {
                container.medications.eventsFor(listOf(occurrenceId))
                    .count { it.status != app.kompas.domain.model.DoseStatus.SNOOZED }
            })
            compose.onNodeWithTag("history-dose-save").performScrollTo().performClick()
            compose.onNodeWithTag("history-time-save").performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.eventsFor(listOf(occurrenceId)).count { it.status != app.kompas.domain.model.DoseStatus.SNOOZED } == 3 } }
            val corrected = runBlocking { container.medications.eventsFor(listOf(occurrenceId)) }
            val taken = corrected.single { it.status == app.kompas.domain.model.DoseStatus.TAKEN }
            assertEquals(corrected.single { it.status == app.kompas.domain.model.DoseStatus.UNKNOWN }.id, taken.supersedesEventId)
            assertEquals(at.toLocalDate(), taken.actualAtUtc?.atZone(zone)?.toLocalDate())
            compose.waitUntil(15000) {
                runCatching {
                    compose.onNodeWithTag(row).assertTextContains(context.getString(R.string.outcome_taken), substring = true)
                    true
                }.getOrDefault(false)
            }
            compose.onNodeWithTag(row).performClick()
            compose.onNodeWithTag("history-dose-delete").performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.history_delete_scheduled)).assertIsDisplayed()
            compose.onNodeWithTag("history-confirm-delete").performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.eventsFor(listOf(occurrenceId)).all { it.status == app.kompas.domain.model.DoseStatus.SNOOZED } } }
            assertEquals(
                listOf(app.kompas.domain.model.DoseStatus.SNOOZED),
                runBlocking { container.medications.eventsFor(listOf(occurrenceId)).map { it.status } },
            )
        } finally {
            runBlocking {
                val db = container.database.require()
                db.withTransaction {
                    val sql = db.openHelper.writableDatabase
                    sql.execSQL("DELETE FROM dose_event WHERE medicationId = ?", arrayOf<Any?>(medId))
                    sql.execSQL("DELETE FROM dose_occurrence WHERE medicationId = ?", arrayOf<Any?>(medId))
                    sql.execSQL("DELETE FROM schedule_version WHERE medicationId = ?", arrayOf<Any?>(medId))
                    sql.execSQL("DELETE FROM medication WHERE id = ?", arrayOf<Any?>(medId))
                }
            }
        }
    }

    @Test fun scrollsAcross730DaysOfThreeCheckIns() {
        val prefix = "bulk-$id-"
        runBlocking {
            val db = container.database.require()
            val zone = container.zones.zoneId()
            val today =
                container.clock
                    .instant()
                    .atZone(zone)
                    .toLocalDate()
            db.withTransaction {
                repeat(730) { day ->
                    repeat(3) { slot ->
                        val at =
                            today
                                .minusDays(day.toLong())
                                .atTime(10, slot)
                                .atZone(zone)
                                .toInstant()
                        val draft =
                            CheckInDraft(
                                at,
                                zone,
                                2,
                                true,
                                4,
                                true,
                                3,
                                true,
                                null,
                                null,
                                emptyList(),
                                null,
                                CheckInSource.APP,
                                null,
                            )
                        container.checkIns.upsert(CheckInRules.assemble(draft, "$prefix$day-$slot", at))
                    }
                }
            }
        }
        val thread = HandlerThread("history-frame-metrics").apply { start() }
        val frames = java.util.Collections.synchronizedList(mutableListOf<Long>())
        val listener =
            android.view.Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
                frames.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION))
            }
        try {
            compose.setContent { KompasTheme(theme = ThemePref.LIGHT) { HistoryRoute(container) } }
            compose.waitUntil(15000) { compose.onAllNodesWithTag("history-days-30").fetchSemanticsNodes().isNotEmpty() }
            val metrics = context.resources.displayMetrics

            fun realSwipe() {
                val descriptor =
                    InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                        "input swipe ${metrics.widthPixels / 2} ${metrics.heightPixels * 3 / 4} " +
                            "${metrics.widthPixels / 2} ${metrics.heightPixels / 4} 600",
                    )
                android.os.ParcelFileDescriptor
                    .AutoCloseInputStream(descriptor)
                    .use { it.readBytes() }
            }
            realSwipe()
            compose.waitForIdle()
            compose.runOnUiThread {
                compose.activity.window.addOnFrameMetricsAvailableListener(
                    listener,
                    Handler(thread.looper),
                )
            }
            repeat(4) { realSwipe() }
            compose.waitForIdle()
            compose.runOnUiThread { compose.activity.window.removeOnFrameMetricsAvailableListener(listener) }
            for (page in 1..24) {
                val loaded = page * 30
                compose.waitUntil(
                    15000,
                ) { compose.onAllNodesWithTag("history-days-$loaded").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("history-list").performScrollToIndex(loaded - 1)
                compose.onNodeWithTag("history-list").performTouchInput { swipeUp(durationMillis = 300) }
            }
            compose.waitUntil(
                15000,
            ) { compose.onAllNodesWithTag("history-days-730").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("history-list").performScrollToIndex(729)
            compose.waitForIdle()
        } finally {
            thread.quitSafely()
            runBlocking {
                val db = container.database.require()
                db.withTransaction {
                    db.openHelper.writableDatabase.execSQL(
                        "DELETE FROM check_in WHERE id LIKE ?",
                        arrayOf<Any?>("$prefix%"),
                    )
                }
            }
        }
        val sorted = synchronized(frames) { frames.sorted() }
        assertEquals(true, sorted.isNotEmpty())
        val p95Ms = sorted[((sorted.size - 1) * 95) / 100] / 1_000_000.0
        println("history-730-days-frame-p95-ms=$p95Ms frames=${sorted.size}")
    }
}
