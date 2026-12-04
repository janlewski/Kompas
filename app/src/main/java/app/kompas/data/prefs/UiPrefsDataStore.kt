package app.kompas.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.kompas.domain.model.AppLanguage
import app.kompas.domain.model.ThemePref
import app.kompas.ui.material.MaterialChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uiPrefsDataStore by preferencesDataStore(name = "ui_prefs")

data class SetupDraft(val page: Int, val reminder: Int)

class UiPrefs(private val context: Context) {
    val material: Flow<MaterialChoice> = context.uiPrefsDataStore.data.map {
        when (it[MATERIAL]) {
            "glass" -> MaterialChoice.Glass
            "solid" -> MaterialChoice.Solid
            else -> MaterialChoice.Auto
        }
    }
    val wallpaperColors: Flow<Boolean> = context.uiPrefsDataStore.data.map { it[WALLPAPER_COLORS] == true }
    suspend fun setMaterial(choice: MaterialChoice) {
        context.uiPrefsDataStore.edit { it[MATERIAL] = choice.name.lowercase() }
    }
    suspend fun setWallpaperColors(enabled: Boolean) {
        context.uiPrefsDataStore.edit { it[WALLPAPER_COLORS] = enabled }
    }
    val language: Flow<AppLanguage> = context.uiPrefsDataStore.data.map { prefs ->
        when (prefs[LANGUAGE]) {
            "pl" -> AppLanguage.PL
            "en" -> AppLanguage.EN
            else -> AppLanguage.SYSTEM
        }
    }
    val theme: Flow<ThemePref> = context.uiPrefsDataStore.data.map { prefs ->
        when (prefs[THEME]) {
            "light" -> ThemePref.LIGHT
            "dark" -> ThemePref.DARK
            else -> ThemePref.SYSTEM
        }
    }
    val setupCompleted: Flow<Boolean?> = context.uiPrefsDataStore.data.map { prefs ->
        prefs[SETUP_COMPLETED]
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.uiPrefsDataStore.edit { prefs ->
            prefs[LANGUAGE] = when (language) {
                AppLanguage.PL -> "pl"
                AppLanguage.EN -> "en"
                AppLanguage.SYSTEM -> "system"
            }
        }
    }

    suspend fun setTheme(theme: ThemePref) {
        context.uiPrefsDataStore.edit { prefs ->
            prefs[THEME] = when (theme) {
                ThemePref.LIGHT -> "light"
                ThemePref.DARK -> "dark"
                ThemePref.SYSTEM -> "system"
            }
        }
    }

    val tourOffered: Flow<Boolean> = context.uiPrefsDataStore.data.map { it[TOUR_OFFERED] == true }
    suspend fun setTourOffered() { context.uiPrefsDataStore.edit { it[TOUR_OFFERED] = true } }

    val setupDraft: Flow<SetupDraft> = context.uiPrefsDataStore.data.map { SetupDraft(it[SETUP_PAGE] ?: 0, it[SETUP_REMINDER] ?: -1) }
    val setupDenied: Flow<Boolean> = context.uiPrefsDataStore.data.map { it[SETUP_DENIED] == true }

    suspend fun migrateSetup() {
        context.uiPrefsDataStore.edit { prefs ->
            migrateLegacySetup(prefs)
        }
    }

    suspend fun setSetupPage(page: Int) { context.uiPrefsDataStore.edit { it[SETUP_PAGE] = page } }
    suspend fun setSetupReminder(value: Int) { context.uiPrefsDataStore.edit { it[SETUP_REMINDER] = value } }
    suspend fun finishSetup(denied: Boolean) {
        context.uiPrefsDataStore.edit {
            it[SETUP_DENIED] = denied
            it[SETUP_COMPLETED] = true
            it.remove(SETUP_PAGE)
            it.remove(SETUP_REMINDER)
        }
    }
    suspend fun clearSetupDenied() { context.uiPrefsDataStore.edit { it[SETUP_DENIED] = false } }

    suspend fun clear() {
        context.uiPrefsDataStore.edit { it.clear() }
    }

    companion object {
        private val MATERIAL = stringPreferencesKey("material")
        private val WALLPAPER_COLORS = booleanPreferencesKey("wallpaper_colors")
        private val LANGUAGE: Preferences.Key<String> = stringPreferencesKey("app_language")
        private val THEME: Preferences.Key<String> = stringPreferencesKey("theme")
        private val SETUP_COMPLETED = booleanPreferencesKey("setupCompleted")
        private val TOUR_OFFERED = booleanPreferencesKey("tourOffered")
        private val SETUP_PAGE = intPreferencesKey("setup_page")
        private val SETUP_REMINDER = intPreferencesKey("setup_reminder")
        private val SETUP_DENIED = booleanPreferencesKey("setup_denied")
        private val ONBOARDING: Preferences.Key<Boolean> = booleanPreferencesKey("onboarding_completed")
    }
}

internal fun migrateLegacySetup(prefs: MutablePreferences) {
    val completed = booleanPreferencesKey("setupCompleted")
    val legacy = booleanPreferencesKey("onboarding_completed")
    val tour = booleanPreferencesKey("tourOffered")
    if (prefs[completed] == null) {
        val wasCompleted = prefs[legacy] == true
        prefs[completed] = wasCompleted
        if (wasCompleted) prefs[tour] = true
    }
    prefs.remove(legacy)
}
