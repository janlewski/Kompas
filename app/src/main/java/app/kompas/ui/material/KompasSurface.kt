package app.kompas.ui.material

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.kompas.ui.theme.KompasFullShape

/**
 * Solid stand-in for the glass and solid materials. Task 9 replaces the fill
 * with frost for [KompasSurfaceKind.Bar], [KompasSurfaceKind.Pill],
 * [KompasSurfaceKind.Sheet] and [KompasSurfaceKind.Menu]; screens keep calling this.
 */
enum class KompasSurfaceKind { Bar, Pill, Sheet, Menu }

@Composable
fun KompasSurface(
    kind: KompasSurfaceKind,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = when (kind) {
        KompasSurfaceKind.Bar -> RoundedCornerShape(0.dp)
        KompasSurfaceKind.Pill -> KompasFullShape
        KompasSurfaceKind.Sheet -> RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        KompasSurfaceKind.Menu -> MaterialTheme.shapes.extraLarge
    }
    val color = when (kind) {
        KompasSurfaceKind.Sheet -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val border = when (kind) {
        KompasSurfaceKind.Sheet, KompasSurfaceKind.Menu ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        else -> null
    }
    Surface(modifier = modifier, shape = shape, color = color, border = border, content = content)
}
