package app.kompas.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.domain.checkin.CheckInRules
import app.kompas.domain.model.SymptomTag
import app.kompas.ui.theme.KompasSpacing
import app.kompas.ui.theme.LocalReducedMotion
import app.kompas.ui.today.TodaySheet
import app.kompas.ui.today.TodayTags
import app.kompas.ui.today.displayLabel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesExpander(
    expanded: Boolean,
    note: String,
    pain: Int?,
    tags: List<SymptomTag>,
    selectedTagIds: List<String>,
    onToggle: () -> Unit,
    onNote: (String) -> Unit,
    onPain: (Int?) -> Unit,
    onTag: (String) -> Unit,
    onAddTag: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var addOpen by remember { mutableStateOf(false) }
    var revealAfterExpansion by remember { mutableStateOf(false) }
    val reveal = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    val description = stringResource(if (expanded) R.string.a11y_notes_expanded else R.string.a11y_notes_collapsed)
    Surface(
        modifier = modifier.fillMaxWidth().bringIntoViewRequester(reveal),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.animateContentSize(
                animationSpec = if (reduced) snap() else tween(durationMillis = 200),
                finishedListener = { _, _ ->
                    if (revealAfterExpansion && expanded) {
                        revealAfterExpansion = false
                        scope.launch {
                            withFrameNanos { }
                            reveal.bringIntoView()
                        }
                    }
                },
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(role = Role.Button) {
                        revealAfterExpansion = !expanded
                        onToggle()
                    }
                    .semantics { contentDescription = description }
                    .padding(horizontal = KompasSpacing.space4)
                    .testTag(TodayTags.NOTES),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KompasSpacing.space2),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notes_title),
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = stringResource(R.string.notes_hint),
                        modifier = Modifier.clearAndSetSemantics {},
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                )
            }
            if (expanded) {
                ExpandedNotes(note, pain, tags, selectedTagIds, onNote, onPain, onTag) { addOpen = true }
            }
        }
    }
    AddTagSheet(
        visible = addOpen,
        onDismiss = { addOpen = false },
        onAdd = { name ->
            addOpen = false
            onAddTag(name)
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedNotes(
    note: String,
    pain: Int?,
    tags: List<SymptomTag>,
    selectedTagIds: List<String>,
    onNote: (String) -> Unit,
    onPain: (Int?) -> Unit,
    onTag: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val bringIntoView = remember { BringIntoViewRequester() }
    var noteFocused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(noteFocused, imeBottom) {
        if (noteFocused) bringIntoView.bringIntoView()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = KompasSpacing.space4, end = KompasSpacing.space4, bottom = KompasSpacing.space4),
        verticalArrangement = Arrangement.spacedBy(KompasSpacing.space3),
    ) {
        OutlinedTextField(
            value = note,
            onValueChange = { if (it.length <= CheckInRules.NOTE_LIMIT) onNote(it) },
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoView)
                .onFocusChanged { noteFocused = it.isFocused }
                .testTag(TodayTags.NOTE_INPUT),
            placeholder = { Text(stringResource(R.string.notes_placeholder)) },
            minLines = 3,
            maxLines = 6,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Default,
            ),
        )
        if (note.length >= CheckInRules.NOTE_COUNTER_FROM) {
            Text(
                text = stringResource(R.string.note_counter, note.length, CheckInRules.NOTE_LIMIT),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (pain == null) {
                    stringResource(R.string.notes_pain)
                } else {
                    stringResource(R.string.notes_pain_value, pain)
                },
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
            )
            if (pain != null) {
                TextButton(
                    onClick = { onPain(null) },
                    modifier = Modifier.testTag(TodayTags.CLEAR_PAIN),
                ) {
                    Text(stringResource(R.string.notes_clear_pain))
                }
            }
        }
        val painLabel = stringResource(R.string.notes_pain)
        val unsetPain = stringResource(R.string.notes_pain_unset)
        var sliderValue by remember(pain) { mutableFloatStateOf((pain ?: 0).toFloat()) }
        Slider(
            value = sliderValue,
            onValueChange = {
                sliderValue = it
                onPain(it.roundToInt().coerceIn(0, 10))
            },
            // A tap on the initial thumb also records an explicit zero.
            onValueChangeFinished = { onPain(sliderValue.roundToInt().coerceIn(0, 10)) },
            valueRange = 0f..10f,
            steps = 9,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TodayTags.PAIN)
                .semantics {
                    contentDescription = painLabel
                    if (pain == null) stateDescription = unsetPain
                },
        )
        Text(
            text = stringResource(R.string.notes_pain_ends),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = stringResource(R.string.notes_symptoms), style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
            verticalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
        ) {
            tags.forEach { tag ->
                SolidChoice(
                    text = tag.displayLabel(),
                    selected = tag.id in selectedTagIds,
                    onClick = { onTag(tag.id) },
                    role = Role.Checkbox,
                    modifier = Modifier.testTag(TodayTags.tag(tag.id)),
                )
            }
            TextPill(
                text = stringResource(R.string.notes_add_tag),
                onClick = onAdd,
                modifier = Modifier.testTag(TodayTags.ADD_TAG),
            )
        }
    }
}

@Composable
private fun AddTagSheet(visible: Boolean, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var name by remember(visible) { mutableStateOf("") }
    TodaySheet(
        visible = visible,
        title = stringResource(R.string.notes_add_tag),
        onDismiss = onDismiss,
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= TAG_NAME_LIMIT) name = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.tag_hint)) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        FilledPill(
            text = stringResource(R.string.action_add),
            onClick = { onAdd(name.trim()) },
            enabled = name.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TodayTags.ADD_TAG_DONE),
        )
        TextPill(
            text = stringResource(R.string.action_cancel),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val TAG_NAME_LIMIT = 80
