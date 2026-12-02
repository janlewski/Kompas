package app.kompas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.ui.theme.KompasFullShape
import app.kompas.ui.today.TodayTags

/**
 * Save stays put above the nav (DESIGN §3.6). In the solid look the strip behind it is opaque.
 */
@Composable
fun SaveBar(
    enabled: Boolean,
    solidStrip: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val disabled = stringResource(R.string.a11y_save_disabled)
    val button = @Composable {
        val scheme = MaterialTheme.colorScheme
        Button(
            onClick = onSave,
            enabled = enabled,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag(TodayTags.SAVE)
                .semantics { if (!enabled) contentDescription = disabled },
            shape = KompasFullShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                disabledContainerColor = scheme.surfaceContainerHighest,
                disabledContentColor = scheme.outline,
            ),
        ) {
            Text(text = stringResource(R.string.action_save))
        }
    }
    if (solidStrip) {
        val border = MaterialTheme.colorScheme.outlineVariant
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TodayTags.SAVE_BAR)
                .drawBehind {
                    drawLine(
                        color = border,
                        start = Offset.Zero,
                        end = Offset(size.width, 0f),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .background(MaterialTheme.colorScheme.surface)
                .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
        ) {
            button()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth().testTag(TodayTags.SAVE_BAR).padding(horizontal = 16.dp, vertical = 12.dp)) {
            button()
        }
    }
}
