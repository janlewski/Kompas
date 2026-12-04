package app.kompas.ui.status

import android.app.NotificationChannel
import android.app.NotificationManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.App
import app.kompas.R
import app.kompas.domain.model.ThemePref
import app.kompas.platform.notify.Channels
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.theme.KompasTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertEquals

@RunWith(AndroidJUnit4::class)
class StatusScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container get() = (context.applicationContext as App).container

    @Test fun actionsAndLargeFontWorkInBothMaterials() {
        runBlocking { container.ensureOpen() }
        val rows = container.statusRows()
        assertEquals(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, rows.single { it.labelRes == R.string.status_dnd }.fix?.action)
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, rows.single { it.labelRes == R.string.status_battery }.fix?.action)
        val material = mutableStateOf(KompasMaterial.Solid)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                KompasTheme(theme = ThemePref.LIGHT, material = material.value) { StatusScreen(container) }
            }
        }
        for (look in listOf(KompasMaterial.Solid, KompasMaterial.Glass)) {
            compose.runOnIdle { material.value = look }
            val dnd = context.getString(R.string.status_dnd)
            val battery = context.getString(R.string.status_battery)
            compose.onNodeWithText(dnd).performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText(dnd).performClick()
            compose.onNodeWithText(context.getString(R.string.status_dnd_info_body)).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.status_dnd_open_access)).assertHasClickAction()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.onNodeWithText(battery).performScrollTo().assertIsDisplayed().assertHasClickAction().assertHeightIsAtLeast(48.dp)
            compose.onNodeWithText(context.getString(R.string.status_doze)).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun resumeRefreshesChannels() {
        runBlocking { container.ensureOpen() }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(Channels.IMPORTANT)
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { KompasTheme(theme = ThemePref.LIGHT) { StatusScreen(container) } } }
        val name = "Status test important channel"
        compose.onNodeWithText(name).assertDoesNotExist()
        compose.runOnUiThread {
            manager.createNotificationChannel(NotificationChannel(Channels.IMPORTANT, name, NotificationManager.IMPORTANCE_HIGH))
            owner.registry.currentState = Lifecycle.State.CREATED
            owner.registry.currentState = Lifecycle.State.RESUMED
        }
        compose.onNodeWithText(name).performScrollTo().assertIsDisplayed()
        manager.deleteNotificationChannel(Channels.IMPORTANT)
    }
}
