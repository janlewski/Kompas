package app.kompas.ui.keyloss

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.StatusRow
import app.kompas.core.result.AppError
import app.kompas.core.result.DbOpenCause

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatabaseProblemScreen(
    error: AppError,
    statusRows: List<StatusRow>,
    onRetry: () -> Unit,
    onStartOver: () -> Unit,
    onOpenFix: (Intent) -> Unit,
    restoreContent: @Composable () -> Unit = {},
) {
    val word = stringResource(R.string.delete_word)
    var armed by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var showSheet by remember { mutableStateOf(false) }
    var showStatus by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (error) {
            is AppError.KeyLost ->
                KeyLostContent(
                    armed = armed,
                    typed = typed,
                    word = word,
                    onArm = { armed = true },
                    onTyped = { typed = it },
                    onContinue = { showSheet = true },
                )
            is AppError.DbOpenFailed ->
                OpenFailedContent(
                    error = error,
                    showStatus = showStatus,
                    statusRows = statusRows,
                    onRetry = onRetry,
                    onToggleStatus = { showStatus = !showStatus },
                    onOpenFix = onOpenFix,
                )
            else ->
                OpenFailedContent(
                    error = AppError.DbOpenFailed(DbOpenCause.OTHER),
                    showStatus = showStatus,
                    statusRows = statusRows,
                    onRetry = onRetry,
                    onToggleStatus = { showStatus = !showStatus },
                    onOpenFix = onOpenFix,
                )
        }
        if (error is AppError.KeyLost) restoreContent()
    }
    if (showSheet) {
        ModalBottomSheet(onDismissRequest = { showSheet = false }) {
            Column(
                Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.key_loss_confirm_title), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.key_loss_confirm_body))
                Button(
                    onClick = onStartOver,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.delete_all))
                }
                TextButton(
                    onClick = { showSheet = false },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

@Composable
private fun KeyLostContent(
    armed: Boolean,
    typed: String,
    word: String,
    onArm: () -> Unit,
    onTyped: (String) -> Unit,
    onContinue: () -> Unit,
) {
    Text(stringResource(R.string.key_loss_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.key_loss_body))
    if (!armed) {
        Button(onClick = onArm, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.key_loss_start_over))
        }
    } else {
        Text(stringResource(R.string.key_loss_typed_hint, word))
        OutlinedTextField(
            value = typed,
            onValueChange = onTyped,
            label = { Text(word) },
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    autoCorrectEnabled = false,
                ),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = onContinue,
            enabled = typed == word,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.action_continue))
        }
    }
}

@Composable
private fun OpenFailedContent(
    error: AppError.DbOpenFailed,
    showStatus: Boolean,
    statusRows: List<StatusRow>,
    onRetry: () -> Unit,
    onToggleStatus: () -> Unit,
    onOpenFix: (Intent) -> Unit,
) {
    Text(stringResource(R.string.db_open_failed_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.db_open_failed_body))
    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.action_retry))
    }
    TextButton(onClick = onToggleStatus, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.menu_status))
    }
    if (showStatus) {
        Text(stringResource(causeText(error.cause)))
        statusRows.forEach { row ->
            TextButton(
                onClick = { row.fix?.let(onOpenFix) },
                enabled = row.fix != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        R.string.status_value,
                        stringResource(row.labelRes),
                        stringResource(if (row.enabled) R.string.status_on else R.string.status_off),
                    ),
                )
            }
        }
    }
}

private fun causeText(cause: DbOpenCause): Int =
    when (cause) {
        DbOpenCause.BUSY -> R.string.db_open_cause_busy
        DbOpenCause.READ_ONLY -> R.string.db_open_cause_readonly
        DbOpenCause.IO -> R.string.db_open_cause_io
        DbOpenCause.MIGRATION -> R.string.db_open_cause_migration
        DbOpenCause.OTHER -> R.string.db_open_cause_other
    }
