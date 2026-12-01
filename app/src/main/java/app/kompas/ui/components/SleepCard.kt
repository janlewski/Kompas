package app.kompas.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.ui.theme.KompasFullShape
import app.kompas.ui.theme.KompasSpacing
import app.kompas.ui.today.SleepCardMode
import app.kompas.ui.today.TodaySheet
import app.kompas.ui.today.TodayTags

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepCard(
    mode: SleepCardMode,
    presets: List<Int>,
    minutes: Int?,
    summaryMinutes: Int?,
    reused: Boolean,
    yesterdayMinutes: Int?,
    warning: Boolean,
    onPreset: (Int) -> Unit,
    onOther: (Int) -> Unit,
    onYesterday: () -> Unit,
    onAdd: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var otherOpen by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TodayTags.SLEEP),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        when (mode) {
            SleepCardMode.Summary -> SummaryRow(minutes = summaryMinutes ?: 0, onEdit = onEdit)
            SleepCardMode.Add -> AddRow(onAdd = onAdd)
            SleepCardMode.Editor -> Editor(
                presets = presets,
                minutes = minutes,
                reused = reused,
                yesterdayMinutes = yesterdayMinutes,
                warning = warning,
                onPreset = onPreset,
                onOpenOther = { otherOpen = true },
                onYesterday = onYesterday,
            )
        }
    }
    TodaySheet(
        visible = otherOpen,
        title = stringResource(R.string.sleep_other),
        onDismiss = { otherOpen = false },
    ) {
        OtherPicker(
            minutes = minutes,
            presets = presets,
            onConfirm = { chosen ->
                otherOpen = false
                onOther(chosen)
            },
            onCancel = { otherOpen = false },
        )
    }
}

@Composable
private fun SummaryRow(minutes: Int, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KompasSpacing.minTouchTarget)
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(horizontal = KompasSpacing.space4)
            .testTag(TodayTags.EDIT_SLEEP)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.sleep_summary, durationLabel(minutes)),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(R.string.action_edit),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun AddRow(onAdd: () -> Unit) {
    TextPill(
        text = stringResource(R.string.sleep_add),
        onClick = onAdd,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = KompasSpacing.space2, vertical = KompasSpacing.space1)
            .testTag(TodayTags.ADD_SLEEP),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Editor(
    presets: List<Int>,
    minutes: Int?,
    reused: Boolean,
    yesterdayMinutes: Int?,
    warning: Boolean,
    onPreset: (Int) -> Unit,
    onOpenOther: () -> Unit,
    onYesterday: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(KompasSpacing.space4),
        verticalArrangement = Arrangement.spacedBy(KompasSpacing.space3),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = stringResource(R.string.sleep_title), style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.sleep_last_night),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
            verticalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
        ) {
            presets.forEach { preset ->
                val selected = !reused && minutes == preset
                SolidChoice(
                    text = durationLabel(preset),
                    selected = selected,
                    onClick = { onPreset(preset) },
                    contentDescription = sleepDescription(preset),
                    modifier = Modifier.testTag(TodayTags.preset(preset)),
                )
            }
            val otherSelected = minutes != null && !reused && minutes !in presets
            SolidChoice(
                text = stringResource(R.string.sleep_other),
                selected = otherSelected,
                onClick = onOpenOther,
                modifier = Modifier.testTag(TodayTags.OTHER),
            )
        }
        if (yesterdayMinutes != null) {
            YesterdayButton(
                minutes = yesterdayMinutes,
                selected = reused && minutes == yesterdayMinutes,
                onClick = onYesterday,
            )
        }
        if (warning) {
            Text(
                text = stringResource(R.string.sleep_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun YesterdayButton(minutes: Int, selected: Boolean, onClick: () -> Unit) {
    val duration = durationLabel(minutes)
    val label = if (selected) {
        stringResource(R.string.sleep_reused, duration)
    } else {
        stringResource(R.string.sleep_same_as_yesterday, duration)
    }
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = KompasSpacing.minTouchTarget)
            .testTag(TodayTags.SAME_YESTERDAY)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onClick),
        shape = KompasFullShape,
        color = if (selected) scheme.primary else scheme.primaryContainer,
        contentColor = if (selected) scheme.onPrimary else scheme.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(KompasSpacing.space2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (selected) Icons.Outlined.Check else Icons.Outlined.Repeat,
                contentDescription = null,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OtherPicker(
    minutes: Int?,
    presets: List<Int>,
    onConfirm: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    val hoursStart = if (minutes != null && minutes !in presets) minutes / 60 else 7
    val minuteStart = if (minutes != null && minutes !in presets) (minutes % 60) / 15 * 15 else 0
    var hours by remember(minutes, presets) { mutableIntStateOf(hoursStart) }
    var quarter by remember(minutes, presets) { mutableIntStateOf(minuteStart) }
    Text(
        text = durationLabel(hours * 60 + quarter),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
        verticalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
    ) {
        (0..23).forEach { hour ->
            SolidChoice(
                text = stringResource(R.string.sleep_hours_chip, hour),
                selected = hours == hour,
                onClick = { hours = hour },
                contentDescription = pluralStringResource(R.plurals.a11y_sleep_hours, hour, hour),
                modifier = Modifier.testTag(TodayTags.hour(hour)),
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap)) {
        listOf(0, 15, 30, 45).forEach { minute ->
            SolidChoice(
                text = stringResource(R.string.sleep_minutes_chip, minute),
                selected = quarter == minute,
                onClick = { quarter = minute },
                modifier = Modifier.testTag(TodayTags.minute(minute)),
            )
        }
    }
    FilledPill(
        text = stringResource(R.string.action_done),
        onClick = { onConfirm(hours * 60 + quarter) },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TodayTags.OTHER_DONE),
    )
    TextPill(
        text = stringResource(R.string.action_cancel),
        onClick = onCancel,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun durationLabel(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) {
        stringResource(R.string.sleep_hours_chip, hours)
    } else {
        stringResource(R.string.sleep_duration_hm, hours, rest)
    }
}

@Composable
private fun sleepDescription(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) {
        pluralStringResource(R.plurals.a11y_sleep_hours, hours, hours)
    } else {
        durationLabel(minutes)
    }
}
