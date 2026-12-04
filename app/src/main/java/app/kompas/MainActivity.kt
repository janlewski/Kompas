package app.kompas

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kompas.domain.model.AppLanguage
import app.kompas.ui.KompasApp
import app.kompas.ui.theme.KompasTheme
import app.kompas.ui.material.MaterialChoice

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as App).container
        setContent {
            val language = container.prefs.language.collectAsStateWithLifecycle(initialValue = null).value
            val theme = container.prefs.theme.collectAsStateWithLifecycle(
                initialValue = app.kompas.domain.model.ThemePref.SYSTEM,
            ).value
            val material = container.prefs.material.collectAsStateWithLifecycle(initialValue = MaterialChoice.Auto).value
            val wallpaperColors = container.prefs.wallpaperColors.collectAsStateWithLifecycle(initialValue = false).value
            LaunchedEffect(language) {
                if (language == null) return@LaunchedEffect
                val locales = when (language) {
                    AppLanguage.PL -> LocaleListCompat.forLanguageTags("pl")
                    AppLanguage.EN -> LocaleListCompat.forLanguageTags("en")
                    AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
                }
                if (AppCompatDelegate.getApplicationLocales() != locales) {
                    AppCompatDelegate.setApplicationLocales(locales)
                }
            }
            KompasTheme(theme = theme, materialChoice = material, dynamicColor = wallpaperColors) {
                KompasApp(container)
            }
        }
    }
}
