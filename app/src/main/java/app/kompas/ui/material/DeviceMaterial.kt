package app.kompas.ui.material

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberResolvedMaterial(
    choice: MaterialChoice = MaterialChoice.Auto,
    contrastOverride: Float? = null,
): KompasMaterial {
    val context = LocalContext.current
    val powerSave = rememberPowerSave(context)
    val contrast = contrastOverride ?: rememberSystemContrast(context)
    val lowRam = remember(context) {
        context.getSystemService(ActivityManager::class.java).isLowRamDevice
    }
    val blurEnabled = rememberBlurEffectsEnabled(context)
    return resolveMaterial(
        MaterialSignals(
            sdkInt = Build.VERSION.SDK_INT,
            choice = choice,
            contrast = contrast,
            powerSave = powerSave,
            lowRam = lowRam,
            blurEffectsEnabled = blurEnabled,
        ),
    )
}

@Composable
private fun rememberPowerSave(context: Context): Boolean {
    val manager = remember(context) { context.getSystemService(PowerManager::class.java) }
    var enabled by remember { mutableStateOf(manager.isPowerSaveMode) }
    DisposableEffect(context, manager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                enabled = manager.isPowerSaveMode
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose { context.unregisterReceiver(receiver) }
    }
    return enabled
}

@Composable
fun rememberIncreasedContrast(forced: Boolean): Boolean {
    val contrast = rememberSystemContrast(LocalContext.current)
    return forced || contrast > 0f
}

@Composable
private fun rememberSystemContrast(context: Context): Float {
    val supported = Build.VERSION.SDK_INT >= 34
    val manager = remember(context) {
        if (supported) context.getSystemService(UiModeManager::class.java) else null
    }
    var contrast by remember {
        mutableFloatStateOf(if (supported && manager != null) manager.getContrast() else 0f)
    }
    DisposableEffect(manager, supported) {
        if (!supported || manager == null) {
            onDispose { }
        } else {
            val listener = UiModeManager.ContrastChangeListener { value -> contrast = value }
            manager.addContrastChangeListener(context.mainExecutor, listener)
            onDispose { manager.removeContrastChangeListener(listener) }
        }
    }
    return contrast
}

@Composable
private fun rememberBlurEffectsEnabled(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 31) return false
    val manager = remember(context) { context.getSystemService(WindowManager::class.java) }
    var enabled by remember { mutableStateOf(manager.isCrossWindowBlurEnabled) }
    DisposableEffect(manager) {
        val listener = java.util.function.Consumer<Boolean> { value -> enabled = value }
        manager.addCrossWindowBlurEnabledListener(listener)
        onDispose { manager.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}
