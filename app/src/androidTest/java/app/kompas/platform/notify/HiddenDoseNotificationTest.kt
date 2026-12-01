package app.kompas.platform.notify

import android.app.Notification
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.core.time.DstResolution
import app.kompas.domain.model.AlarmItem
import app.kompas.domain.model.AlarmKind
import app.kompas.domain.model.DoseOccurrence
import app.kompas.domain.model.DoseOccurrenceState
import app.kompas.domain.model.Medication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class HiddenDoseNotificationTest {
    @Test
    fun hiddenNameStillHasThreeActionsAndNoName() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "SecretMedNameXYZ"
        val factory = NotificationFactory(context)
        val medication = Medication(id = "med-1", name = name, strengthText = null, form = null, createdAtUtc = Instant.EPOCH, archivedAtUtc = null)
        val occurrence = DoseOccurrence(
            id = "occ-1",
            medicationId = medication.id,
            scheduleVersionId = "ver-1",
            localDate = LocalDate.of(2026, 1, 5),
            localTime = LocalTime.of(8, 0),
            zoneId = ZoneOffset.UTC,
            scheduledAtUtc = Instant.EPOCH,
            dstResolution = DstResolution.NORMAL,
            plannedDoseAmount = "1",
            plannedDoseUnit = null,
            state = DoseOccurrenceState.PLANNED,
        )
        val notification = factory.buildItem(
            item = AlarmItem(AlarmKind.DOSE, occurrence.id, silent = false),
            medications = mapOf(medication.id to medication),
            occurrences = mapOf(occurrence.id to occurrence),
            showNames = false,
            snoozeMinutes = 10,
        )
        assertEquals(3, notification.actions?.size)
        val visible = listOf(
            notification.extras.getCharSequence(Notification.EXTRA_TITLE),
            notification.extras.getCharSequence(Notification.EXTRA_TEXT),
            notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
        ).joinToString(" ")
        assertFalse(visible.contains(name))
        notification.extras.keySet().forEach { key ->
            assertFalse(notification.extras.get(key).toString().contains(name))
        }
        notification.actions.orEmpty().forEach { action ->
            assertFalse(action.title?.contains(name) == true)
        }
    }
}
