package app.kompas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.kompas.R
import app.kompas.ui.theme.KompasSpacing

/**
 * One labelled choice in a rating row (DESIGN §3.2).
 * Unselected and selected use the same colours on every row. [position] is 1-based and is
 * spoken as "n of 5"; it is not drawn.
 */
@Composable
fun RatingChoice(
    label: String,
    selected: Boolean,
    position: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    require(position in 1..5)
    val description = stringResource(R.string.rating_choice_semantics, label, position)
    val scheme = MaterialTheme.colorScheme
    val container = if (selected) scheme.primary else scheme.surfaceContainerHighest
    val content = if (selected) scheme.onPrimary else scheme.onSurface
    Box(
        modifier = modifier
            .defaultMinSize(
                minWidth = KompasSpacing.minTouchTarget,
                minHeight = KompasSpacing.minTouchTarget,
            )
            .clip(MaterialTheme.shapes.large)
            .background(container)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = description }
            .padding(horizontal = KompasSpacing.space1, vertical = KompasSpacing.space1),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            Text(
                text = label,
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
