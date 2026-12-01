package app.kompas.ui.components

import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import app.kompas.R
import app.kompas.ui.theme.KompasSpacing
import app.kompas.ui.today.TodayTags

/**
 * One rating row: a label, the selected word, and five equal choices (DESIGN §3.2).
 * At 200% font the choices wrap instead of truncating.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RatingRow(
    rowKey: String,
    label: String,
    choiceLabels: List<String>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(choiceLabels.size == 5)
    val selectedWord = selected?.let { choiceLabels[it - 1] }
    val header = if (selectedWord == null) {
        label
    } else {
        stringResource(R.string.a11y_rating_row, label, selectedWord)
    }
    val echo = selectedWord ?: stringResource(R.string.rating_echo_empty)
    val echoColor = if (selectedWord == null) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    }
    val view = LocalView.current
    val wrap = LocalDensity.current.fontScale >= 2f
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = header },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics {},
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = echo,
                modifier = Modifier
                    .testTag(TodayTags.echo(rowKey))
                    .clearAndSetSemantics {},
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selectedWord == null) FontWeight.Medium else FontWeight.SemiBold,
                color = echoColor,
            )
        }
        if (wrap) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
                verticalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
            ) {
                choiceLabels.forEachIndexed { index, word ->
                    RatingChoiceButton(rowKey, word, index, selected, view, onSelect)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
            ) {
                choiceLabels.forEachIndexed { index, word ->
                    RatingChoiceButton(
                        rowKey,
                        word,
                        index,
                        selected,
                        view,
                        onSelect,
                        Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun RatingChoiceButton(
    rowKey: String,
    word: String,
    index: Int,
    selected: Int?,
    view: View,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val value = index + 1
    RatingChoice(
        label = word,
        selected = selected == value,
        position = value,
        onClick = {
            view.kompasTick()
            onSelect(value)
        },
        modifier = modifier.testTag(TodayTags.rating(rowKey, value)),
    )
}
