package app.kompas.ui.material

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import app.kompas.ui.theme.KompasFullShape
import app.kompas.ui.theme.LocalKompasColors

enum class KompasSurfaceKind { Bar, Pill, Sheet, Menu }

enum class KompasRim { None, Top, Bottom, All }

@Composable
fun KompasSurface(
    kind: KompasSurfaceKind,
    modifier: Modifier = Modifier,
    rim: KompasRim = KompasRim.All,
    content: @Composable () -> Unit,
) {
    val material = LocalKompasMaterial.current
    if (material == KompasMaterial.Solid) {
        SolidSurface(kind = kind, modifier = modifier, content = content)
    } else {
        GlassSurface(kind = kind, rim = rim, modifier = modifier, content = content)
    }
}

@Composable
private fun SolidSurface(
    kind: KompasSurfaceKind,
    modifier: Modifier,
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

@Composable
private fun GlassSurface(
    kind: KompasSurfaceKind,
    rim: KompasRim,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalKompasColors.current
    val backdrop = LocalKompasBackdrop.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind {
                val layer = backdrop?.layer
                if (layer != null && (kind == KompasSurfaceKind.Bar || kind == KompasSurfaceKind.Pill)) {
                    val delta = backdrop.origin - origin
                    val radius = 20.dp.toPx()
                    layer.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                    translate(left = delta.x, top = delta.y) {
                        drawLayer(layer)
                    }
                    layer.renderEffect = null
                }
                drawRect(colors.glassFill)
                drawRim(rim, colors.glassRim)
            },
        content = { content() },
    )
}

private fun DrawScope.drawRim(rim: KompasRim, color: Color) {
    if (rim == KompasRim.None) return
    val stroke = 1.dp.toPx()
    if (rim == KompasRim.All) {
        drawRect(color = color, style = Stroke(width = stroke))
        return
    }
    val y = if (rim == KompasRim.Top) stroke / 2f else size.height - stroke / 2f
    drawLine(
        color = color,
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = stroke,
    )
}
