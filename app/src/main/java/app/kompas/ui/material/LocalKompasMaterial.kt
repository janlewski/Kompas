package app.kompas.ui.material

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer

val LocalKompasMaterial = staticCompositionLocalOf { KompasMaterial.Solid }

/**
 * The recorded page, in root coordinates, so a bar can blur the pixels behind it.
 * Null when the caller is outside the shell, such as a test that only draws one control.
 */
class KompasBackdrop {
    var layer: GraphicsLayer? = null
    var origin: Offset = Offset.Zero
}

val LocalKompasBackdrop = staticCompositionLocalOf<KompasBackdrop?> { null }
