package app.kompas.ui.settings

import android.app.ActivityManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kompas.AppContainer
import app.kompas.BuildConfig
import app.kompas.R
import app.kompas.domain.model.AppLanguage
import app.kompas.domain.model.QuickRateDimension
import app.kompas.domain.model.ThemePref
import app.kompas.domain.model.TILE_MENTAL
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.TILE_PHYSICAL
import app.kompas.domain.model.TILE_SLEEP
import app.kompas.domain.model.TILE_STRESS
import app.kompas.ui.material.MaterialChoice
import app.kompas.ui.material.rememberBlurEffectsEnabled
import app.kompas.ui.material.rememberIncreasedContrast
import app.kompas.ui.material.rememberPowerSave
import app.kompas.ui.nav.AppDestination
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(container: AppContainer, page: AppDestination, replay: () -> Unit, open: (AppDestination) -> Unit) {
    val scope = rememberCoroutineScope()
    val settings by remember(container) { container.settings.observe() }.collectAsStateWithLifecycle(initialValue = null)
    val model = settings ?: return
    val language by container.prefs.language.collectAsStateWithLifecycle(initialValue = AppLanguage.SYSTEM)
    val theme by container.prefs.theme.collectAsStateWithLifecycle(initialValue = ThemePref.SYSTEM)
    val material by container.prefs.material.collectAsStateWithLifecycle(initialValue = MaterialChoice.Auto)
    val wallpaper by container.prefs.wallpaperColors.collectAsStateWithLifecycle(initialValue = false)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        when (page) {
            AppDestination.Settings -> {
                SettingsRow(R.string.look_title, stringResource(themeLabel(theme))) { open(AppDestination.Look) }
                SettingsRow(R.string.settings_language, stringResource(languageLabel(language))) { open(AppDestination.Look) }
                SettingsRow(R.string.settings_tiles, stringResource(R.string.settings_tiles_summary, Integer.bitCount(model.enabledTilesMask))) { open(AppDestination.SettingsTiles) }
                SwitchRow(R.string.settings_same, if (model.sameAsLastEnabled) R.string.settings_on else R.string.settings_off, model.sameAsLastEnabled) {
                    scope.launch { container.settings.setSameAsLast(it) }
                }
                SettingsRow(R.string.settings_presets_title, stringResource(R.string.settings_preset_values, model.sleepPresetMinutes.joinToString(", "))) { open(AppDestination.SettingsPresets) }
                var quickOpen by rememberSaveable { mutableStateOf(false) }
                SettingsRow(R.string.settings_quick, stringResource(quickLabel(model.quickRateDimension))) { quickOpen = true }
                if (quickOpen) {
                    AlertDialog(onDismissRequest = { quickOpen = false }, title = { Text(stringResource(R.string.settings_quick)) },
                        text = { Column(Modifier.selectableGroup()) { Text(stringResource(R.string.settings_quick_summary)); QuickRateDimension.entries.forEach { dimension ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = dimension == model.quickRateDimension, role = Role.RadioButton, onClick = { scope.launch { container.settings.setQuickRate(dimension) }; quickOpen = false }), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = dimension == model.quickRateDimension, onClick = null)
                                Text(stringResource(quickLabel(dimension)))
                            }
                        } } }, confirmButton = { TextButton(onClick = { quickOpen = false }) { Text(stringResource(R.string.action_cancel)) } })
                }
                SettingsRow(R.string.menu_reminders, stringResource(R.string.settings_reminders_summary)) { open(AppDestination.Reminders) }
                SettingsRow(R.string.menu_status, stringResource(R.string.settings_status_summary)) { open(AppDestination.Status) }
                SettingsRow(R.string.menu_backup, stringResource(R.string.settings_backup_summary)) { open(AppDestination.Backup) }
                SettingsRow(R.string.settings_help_title, stringResource(R.string.settings_help_summary)) { open(AppDestination.SettingsHelp) }
                SettingsRow(R.string.settings_about, stringResource(R.string.about_version, BuildConfig.VERSION_NAME)) { open(AppDestination.SettingsAbout) }
                SettingsRow(R.string.delete_all, stringResource(R.string.settings_delete_summary)) { open(AppDestination.SettingsDelete) }
            }
            AppDestination.Look -> LookPage(container, material, wallpaper, theme, language, replay)
            AppDestination.SettingsTiles -> {
                val tiles = listOf(TILE_SLEEP to R.string.tile_sleep, TILE_STRESS to R.string.tile_stress, TILE_PHYSICAL to R.string.tile_physical, TILE_MENTAL to R.string.tile_mental, TILE_NOTES to R.string.tile_notes)
                tiles.forEach { (bit, title) ->
                    val checked = model.enabledTilesMask and bit != 0
                    SwitchRow(title, if (checked) R.string.settings_on else R.string.settings_off, checked) { enabled ->
                        scope.launch { container.settings.setTile(bit, enabled) }
                    }
                }
            }
            AppDestination.SettingsPresets -> PresetsPage(model.sleepPresetMinutes) { scope.launch { container.settings.setSleepPresets(it) } }
            AppDestination.SettingsHelp -> {
                SettingsRow(R.string.tour_replay, stringResource(R.string.settings_help_summary), replay)
                Text(stringResource(R.string.help_body), Modifier.padding(vertical = 16.dp))
            }
            AppDestination.SettingsAbout -> {
                val context = LocalContext.current
                var licenses by remember { mutableStateOf("") }
                LaunchedEffect(Unit) { licenses = context.assets.open("THIRD_PARTY_NOTICES.txt").bufferedReader().use { it.readText() } }
                Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
                Text(stringResource(R.string.about_statement))
                Text(stringResource(R.string.licenses), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
                Text(licenses)
            }
            AppDestination.SettingsDelete -> DeletePage(container)
            else -> Unit
        }
    }
}

@Composable
private fun SettingsRow(@StringRes title: Int, summary: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 8.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}

@Composable
private fun SwitchRow(@StringRes title: Int, @StringRes summary: Int, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).heightIn(min = 64.dp).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
    HorizontalDivider()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookPage(container: AppContainer, material: MaterialChoice, wallpaper: Boolean, theme: ThemePref, language: AppLanguage, replay: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val contrast = rememberIncreasedContrast(false)
    val power = rememberPowerSave(context)
    val blur = rememberBlurEffectsEnabled(context)
    val lowRam = remember { context.getSystemService(ActivityManager::class.java).isLowRamDevice }
    val available = Build.VERSION.SDK_INT >= 31
    val checked = available && when (material) { MaterialChoice.Glass -> true; MaterialChoice.Solid -> false; MaterialChoice.Auto -> !lowRam }
    val reason = when {
        !available -> R.string.look_glass_unsupported
        contrast -> R.string.look_glass_contrast
        power -> R.string.look_glass_power
        !blur -> R.string.look_glass_blur
        lowRam -> R.string.look_glass_lowram
        else -> R.string.look_glass_available
    }
    SwitchRow(R.string.look_glass, R.string.look_glass_desc, checked, available) { scope.launch { container.prefs.setMaterial(if (it) MaterialChoice.Glass else MaterialChoice.Solid) } }
    Text(stringResource(reason), Modifier.padding(horizontal = 8.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    SettingsRow(R.string.look_hc, stringResource(if (contrast) R.string.settings_on else R.string.settings_off) + " · " + stringResource(R.string.look_hc_desc)) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
    Text(stringResource(R.string.settings_theme), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemePref.entries.forEach { value -> FilterChip(selected = theme == value, onClick = { scope.launch { container.prefs.setTheme(value) } }, label = { Text(stringResource(themeLabel(value))) }) }
    }
    SwitchRow(R.string.look_dynamic, R.string.look_dynamic_desc, wallpaper, available) { scope.launch { container.prefs.setWallpaperColors(it) } }
    Text(stringResource(R.string.look_dynamic_note), Modifier.padding(horizontal = 8.dp, vertical = 8.dp), style = MaterialTheme.typography.bodyMedium)
    Text(stringResource(R.string.settings_language), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppLanguage.entries.forEach { value -> FilterChip(selected = language == value, onClick = { scope.launch { container.prefs.setLanguage(value) } }, label = { Text(stringResource(languageLabel(value))) }) }
    }
    SettingsRow(R.string.tour_replay, stringResource(R.string.settings_help_summary), replay)
}

@Composable
private fun PresetsPage(presets: List<Int>, save: (List<Int>) -> Unit) {
    var text by rememberSaveable { mutableStateOf(presets.joinToString(", ")) }
    val valid = parsePresets(text) != null
    Text(stringResource(R.string.settings_presets_explain), Modifier.padding(vertical = 12.dp))
    OutlinedTextField(value = text, onValueChange = { input ->
        text = input
        parsePresets(input)?.let(save)
    }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.settings_presets)) }, isError = !valid,
        supportingText = { if (!valid) Text(stringResource(R.string.settings_presets_invalid)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text))
}

internal fun parsePresets(input: String): List<Int>? {
    val values = input.split(',').map { it.trim().toIntOrNull() }
    if (values.size !in 1..4 || values.any { it == null || it !in 0..1440 } || values.distinct().size != values.size) return null
    return values.filterNotNull()
}

@Composable
private fun DeletePage(container: AppContainer) {
    var text by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val word = stringResource(R.string.delete_word)
    Text(stringResource(R.string.delete_all_hint), Modifier.padding(vertical = 12.dp))
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.delete_word)) })
    TextButton(onClick = { confirm = true }, enabled = text == word, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.delete_all)) }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text(stringResource(R.string.settings_delete_confirm_title)) }, text = { Text(stringResource(R.string.settings_delete_confirm_body)) },
        confirmButton = { TextButton(onClick = { confirm = false; container.appScope.launch { container.deleteAll() } }, modifier = Modifier.testTag("delete_all_confirm")) { Text(stringResource(R.string.delete_all)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } })
}

private fun languageLabel(value: AppLanguage): Int = when (value) { AppLanguage.SYSTEM -> R.string.language_system; AppLanguage.PL -> R.string.language_pl; AppLanguage.EN -> R.string.language_en }
private fun themeLabel(value: ThemePref): Int = when (value) { ThemePref.SYSTEM -> R.string.theme_system; ThemePref.LIGHT -> R.string.theme_light; ThemePref.DARK -> R.string.theme_dark }
private fun quickLabel(value: QuickRateDimension): Int = when (value) { QuickRateDimension.OFF -> R.string.settings_off; QuickRateDimension.STRESS -> R.string.tile_stress; QuickRateDimension.PHYSICAL -> R.string.tile_physical; QuickRateDimension.MENTAL -> R.string.tile_mental }
