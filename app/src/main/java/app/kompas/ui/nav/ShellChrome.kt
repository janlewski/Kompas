package app.kompas.ui.nav

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Measured bar heights. [contentUnderBars] is true when Today draws underneath them. */
@Immutable
data class ShellChrome(
    val top: Dp,
    val bottom: Dp,
    val contentUnderBars: Boolean,
)

val LocalShellChrome = staticCompositionLocalOf {
    ShellChrome(top = 0.dp, bottom = 0.dp, contentUnderBars = false)
}
