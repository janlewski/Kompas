package app.kompas.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import app.kompas.R
import app.kompas.domain.model.ThemePref
import app.kompas.ui.theme.KompasSpacing
import app.kompas.ui.theme.KompasTheme

@Preview(name = "Light", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Light 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FilledPillPreview() {
    PreviewFrame {
        FilledPill(text = stringResource(R.string.action_save), onClick = {})
    }
}

@Preview(name = "Light", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Light 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TonalPillPreview() {
    PreviewFrame {
        TonalPill(text = stringResource(R.string.action_save), onClick = {})
    }
}

@Preview(name = "Light", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Light 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TextPillPreview() {
    PreviewFrame {
        TextPill(text = stringResource(R.string.action_save), onClick = {})
    }
}

@Preview(name = "Light", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Light 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PillPreview() {
    PreviewFrame {
        Pill(
            text = stringResource(R.string.action_save),
            onClick = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview(name = "Light", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark", widthDp = 360, fontScale = 1f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Light 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Dark 200%", widthDp = 360, fontScale = 2f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RatingChoicePreview() {
    PreviewFrame {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KompasSpacing.choiceGap),
        ) {
            RatingChoice(
                label = stringResource(R.string.stress_1),
                selected = false,
                position = 1,
                onClick = {},
                modifier = Modifier.weight(1f),
            )
            RatingChoice(
                label = stringResource(R.string.stress_2),
                selected = true,
                position = 2,
                onClick = {},
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PreviewFrame(content: @Composable () -> Unit) {
    KompasTheme(theme = ThemePref.SYSTEM) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(KompasSpacing.space4)) {
                content()
            }
        }
    }
}
