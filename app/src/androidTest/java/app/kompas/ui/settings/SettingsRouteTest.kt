package app.kompas.ui.settings

import android.app.PendingIntent
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.R
import app.kompas.core.crypto.DbKeyManager
import app.kompas.core.crypto.KeystoreKeyWrapper
import app.kompas.domain.model.CheckInReminder
import app.kompas.domain.model.QuickRateDimension
import app.kompas.domain.model.ThemePref
import app.kompas.platform.alarms.AlarmReceiver
import app.kompas.platform.alarms.AlarmScheduler
import app.kompas.platform.notify.Channels
import app.kompas.ui.KompasApp
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.nav.AppDestination
import app.kompas.ui.nav.ShellTags
import app.kompas.ui.theme.KompasTheme
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsRouteTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container get() = (context.applicationContext as App).container
    private fun text(id: Int) = context.getString(id)

    @Before fun prepare() = runBlocking {
        container.ensureOpen()
        container.prefs.clear()
        container.settings.setQuickRate(QuickRateDimension.OFF)
        container.settings.setTiles(31)
    }

    @Test fun tilesAndQuickRateUpdateDatabase() {
        val page = mutableStateOf(AppDestination.Settings)
        compose.setContent { KompasTheme(ThemePref.LIGHT) { SettingsRoute(container, page.value, {}, { page.value = it }) } }
        compose.waitUntil(10000) { compose.onAllNodes(androidx.compose.ui.test.hasText(text(R.string.settings_quick))).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text(R.string.settings_quick)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.tile_stress)).performClick()
        compose.waitUntil(10000) { runBlocking { container.settings.get().quickRateDimension == QuickRateDimension.STRESS } }
        compose.onNodeWithText(text(R.string.settings_tiles)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.tile_sleep)).performClick()
        compose.waitUntil(10000) { runBlocking { container.settings.get().enabledTilesMask and 1 == 0 } }
    }

    @Test fun lookControlsRemainReachableAtDoubleFontInBothMaterials() {
        val material = mutableStateOf(KompasMaterial.Solid)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                KompasTheme(ThemePref.LIGHT, material = material.value) { SettingsRoute(container, AppDestination.Look, {}, {}) }
            }
        }
        compose.waitUntil(10000) { compose.onAllNodes(androidx.compose.ui.test.hasText(text(R.string.look_glass))).fetchSemanticsNodes().isNotEmpty() }
        for (look in listOf(KompasMaterial.Solid, KompasMaterial.Glass)) {
            compose.runOnIdle { material.value = look }
            compose.onNodeWithText(text(R.string.look_glass)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(text(R.string.look_hc)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(text(R.string.look_dynamic)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(text(R.string.tour_replay)).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun deleteAllCancelsAlarmReplacesKeysAndReturnsToSetup() {
        if (Build.VERSION.SDK_INT >= 33) {
            ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
                "pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS",
            )).use { it.readBytes() }
        }
        val notifications = context.getSystemService(NotificationManager::class.java)
        notifications.notify(731, NotificationCompat.Builder(context, Channels.STATUS)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("test").build())
        assertTrue(notifications.activeNotifications.any { it.id == 731 })
        val (registration, oldBlob) = runBlocking {
            container.prefs.finishSetup(false)
            container.prefs.setTourOffered()
            container.reminders.save(CheckInReminder("delete-test", LocalTime.now().plusHours(1), 127, true, null, Instant.now()))
            container.scheduler.reconcile("delete-test")
            container.alarms.registered().first() to context.noBackupFilesDir.resolve(DbKeyManager.FILE_NAME).readBytes()
        }
        val pending = PendingIntent.getBroadcast(context, registration.requestCode,
            Intent(context, AlarmReceiver::class.java).putExtra(AlarmScheduler.EXTRA_ID, registration.id),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        assertNotNull(pending)
        compose.setContent { KompasTheme(ThemePref.LIGHT) { KompasApp(container) } }
        compose.waitUntil(10000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag(ShellTags.MENU)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag(ShellTags.MENU).performClick()
        compose.onNodeWithTag(ShellTags.menu(AppDestination.Settings)).performClick()
        compose.onNodeWithText(text(R.string.delete_all)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.delete_word)).performTextInput(text(R.string.delete_word))
        compose.onNode(hasText(text(R.string.delete_all)) and hasClickAction()).performClick()
        compose.onNodeWithText(text(R.string.settings_delete_confirm_title)).assertIsDisplayed()
        compose.onNodeWithTag("delete_all_confirm").performClick()
        compose.waitUntil(20000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("setup_forward")).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(10000) { runBlocking { container.isReady() && container.reminders.all().isEmpty() } }
        assertTrue(notifications.activeNotifications.none { it.id == 731 })
        assertNull(PendingIntent.getBroadcast(context, registration.requestCode,
            Intent(context, AlarmReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE))
        val newBlob = context.noBackupFilesDir.resolve(DbKeyManager.FILE_NAME).readBytes()
        assertFalse(oldBlob.contentEquals(newBlob))
        val oldWrapped = DbKeyManager.decode(oldBlob)!!
        assertThrows(Exception::class.java) { KeystoreKeyWrapper().unwrap(oldWrapped) }
    }
}
