package app.kompas.ui.nav

import androidx.annotation.StringRes
import app.kompas.R

enum class AppDestination(
    val route: String,
    @StringRes val label: Int,
    val tab: Boolean,
) {
    Today("today", R.string.nav_today, true),
    History("history", R.string.nav_history, true),
    Trends("trends", R.string.nav_trends, true),
    Meds("meds", R.string.nav_meds, true),
    Reminders("reminders", R.string.menu_reminders, false),
    Status("status", R.string.menu_status, false),
    Backup("backup", R.string.menu_backup, false),
    Settings("settings", R.string.menu_settings, false),
    Look("look", R.string.look_title, false),
    SettingsTiles("settings_tiles", R.string.settings_tiles, false),
    SettingsPresets("settings_presets", R.string.settings_presets_title, false),
    SettingsHelp("settings_help", R.string.settings_help_title, false),
    SettingsAbout("settings_about", R.string.settings_about, false),
    SettingsDelete("settings_delete", R.string.delete_all, false),
    Help("help", R.string.menu_help_tour, false),
    ;

    companion object {
        val tabs: List<AppDestination> = entries.filter { it.tab }

        fun fromRoute(route: String?): AppDestination = entries.firstOrNull { it.route == route } ?: Today
    }
}

object ShellTags {
    const val MENU = "menu_open"
    const val BACK = "nav_back"
    const val TOP_BAR = "top_bar"
    const val SHEET_PRIMARY = "sheet_primary"
    const val SHEET_SECONDARY = "sheet_secondary"

    fun tab(destination: AppDestination): String = "tab_${destination.route}"

    fun menu(destination: AppDestination): String = "menu_${destination.route}"
}
