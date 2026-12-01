package app.kompas.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** DESIGN §1.4. [Shapes.extraLarge] is 24 dp here; the sheet radius is [KompasSheetShape]. */
val KompasShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** 50% corner: chips, buttons, Save, the nav indicator. */
val KompasFullShape = CircleShape

/** 28 dp. Sheet corners and the welcome wash. */
val KompasSheetShape = RoundedCornerShape(28.dp)
