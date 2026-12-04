package app.kompas.ui.medications

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.kompas.ui.material.KompasMaterial
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.R
import app.kompas.domain.model.*
import app.kompas.ui.theme.KompasTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MedicationScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container get() = (context.applicationContext as App).container

    @Test fun editorWorksAtLargeFontInBothMaterials() {
        runBlocking { container.ensureOpen() }
        val material = mutableStateOf(KompasMaterial.Solid)
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 2f)) {
                KompasTheme(theme = ThemePref.LIGHT, material = material.value) { MedsScreen(container) }
            }
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText(context.getString(R.string.add_medication)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(context.getString(R.string.add_medication)).performScrollTo().performClick()
        compose.onNodeWithText(context.getString(R.string.meds_add_time)).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        compose.runOnIdle { material.value = KompasMaterial.Glass }
        compose.onNodeWithText(context.getString(R.string.meds_days)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().assertIsDisplayed()
    }

    @Test fun editKeepsPastEventAndShowsVersions() {
        val id = UUID.randomUUID().toString()
        val name = "Medication $id"
        val zone = container.zones.zoneId()
        val yesterday = LocalDate.now(zone).minusDays(1)
        val now = container.clock.instant()
        val version = ScheduleVersion(id, "", 1, yesterday, ScheduleKind.SCHEDULED, "1", "tablet", 127, ZonePolicy.FOLLOW_DEVICE, null, MedImportance.STANDARD, null, now, listOf(LocalTime.of(8, 0)))
        val medication = runBlocking {
            container.ensureOpen()
            val med = container.saveSchedule.create(name, null, null, version)
            // Generate a historical occurrence as it would have existed before the edit.
            container.medications.regenerateAll(yesterday, zone)
            val occurrence = container.medications.occurrences(yesterday, yesterday).single { it.medicationId == med.id }
            container.recordDose.record("action-$id", med.id, occurrence.id, DoseStatus.TAKEN, now.minusSeconds(86400), zone, null, null, null, DoseSource.APP, null)
            med
        }
        val before = runBlocking { container.medications.eventsForMedication(medication.id) }
        try {
            compose.setContent { KompasTheme(theme = ThemePref.LIGHT) { MedsScreen(container) } }
            compose.waitUntil(15000) { compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty() }
            val medicationCard = hasAnyAncestor(hasTestTag("medication-${medication.id}"))
            compose.onNode(medicationCard and hasText(context.getString(R.string.action_edit))).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.field_name)).performTextClearance()
            compose.onNodeWithText(context.getString(R.string.field_name)).performTextInput("Edited $id")
            compose.onNodeWithText(context.getString(R.string.action_save)).performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.versions(medication.id).size == 2 } }
            assertEquals(before, runBlocking { container.medications.eventsForMedication(medication.id) })
            val todayRows = runBlocking { container.medications.occurrences(LocalDate.now(zone), LocalDate.now(zone)) }
                .filter { it.medicationId == medication.id && it.state == DoseOccurrenceState.PLANNED }
            assertEquals(1, todayRows.size)
            val versionHistory = medicationCard and hasText(context.getString(R.string.version_history))
            compose.waitUntil(15000) { compose.onAllNodes(versionHistory).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(versionHistory).performScrollTo().assertIsDisplayed()
            val occurrence = todayRows.single()
            val card = hasAnyAncestor(hasTestTag("med-dose-${occurrence.id}"))
            compose.onNode(card and hasText(context.getString(R.string.action_skip))).performScrollTo().performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.eventsFor(listOf(occurrence.id)).any { it.status == DoseStatus.SKIPPED } } }
            compose.waitUntil(15000) { compose.onAllNodes(card and hasText(context.getString(R.string.action_correct))).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(card and hasText(context.getString(R.string.action_correct))).performScrollTo().performClick()
            compose.onNodeWithText(context.getString(R.string.outcome_unknown)).performClick()
            compose.waitUntil(15000) { runBlocking { container.medications.eventsFor(listOf(occurrence.id)).size == 2 } }
            val corrected = runBlocking { container.medications.eventsFor(listOf(occurrence.id)) }
            assertEquals(corrected.single { it.status == DoseStatus.SKIPPED }.id, corrected.single { it.status == DoseStatus.UNKNOWN }.supersedesEventId)
            compose.waitUntil(15000) { compose.onAllNodes(card and hasText(context.getString(R.string.outcome_unknown))).fetchSemanticsNodes().isNotEmpty() }
        } finally {
            runBlocking {
                val db = container.database.require()
                val sql = db.openHelper.writableDatabase
                sql.execSQL("DELETE FROM dose_event WHERE medicationId = ?", arrayOf<Any?>(medication.id))
                sql.execSQL("DELETE FROM dose_occurrence WHERE medicationId = ?", arrayOf<Any?>(medication.id))
                sql.execSQL("DELETE FROM schedule_time WHERE versionId IN (SELECT id FROM schedule_version WHERE medicationId = ?)", arrayOf<Any?>(medication.id))
                sql.execSQL("DELETE FROM schedule_version WHERE medicationId = ?", arrayOf<Any?>(medication.id))
                sql.execSQL("DELETE FROM medication WHERE id = ?", arrayOf<Any?>(medication.id))
            }
        }
    }
}
