package app.kompas.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import app.kompas.AppContainer
import app.kompas.R
import app.kompas.core.result.BackupProblem
import app.kompas.export.BackupService
import app.kompas.export.OpenedBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun RestoreControls(container: AppContainer, service: BackupService) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var passphrase by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    var opened by remember { mutableStateOf<OpenedBackup.Ready?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) {
            uri = it
            opened = null
            confirmation = ""
            error = null
        }
    }
    Button(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !busy) {
        Text(stringResource(R.string.backup_import))
    }
    if (uri != null && opened == null) {
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text(stringResource(R.string.passphrase)) },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            enabled = !busy,
        )
        TextButton(onClick = { visible = !visible }, enabled = !busy) {
            Text(stringResource(if (visible) R.string.backup_hide_passphrase else R.string.backup_show_passphrase))
        }
        Button(enabled = !busy, onClick = {
            val selected = uri ?: return@Button
            val secret = passphrase.toCharArray()
            passphrase = ""
            busy = true
            error = null
            scope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val file = context.contentResolver.openInputStream(selected)?.use { input ->
                            val output = ByteArrayOutputStream()
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                if (output.size().toLong() + count > MAX_FILE_BYTES) throw ImportTooLarge()
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        } ?: throw IOException("no stream")
                        service.open(file, secret)
                    }
                    when (result) {
                        is OpenedBackup.Ready -> opened = result
                        is OpenedBackup.Failed -> error = result.problem.messageResource()
                    }
                } catch (_: ImportTooLarge) {
                    error = R.string.backup_limit
                } catch (_: Exception) {
                    error = R.string.backup_read_error
                } finally {
                    secret.fill('\u0000')
                    busy = false
                }
            }
        }) { Text(stringResource(R.string.import_open)) }
    }
    opened?.let { backup ->
        val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
            .withZone(container.zones.zoneId()).format(Instant.ofEpochMilli(backup.exportedAtUtc))
        Text(stringResource(R.string.import_summary, date, backup.appVersion))
        TABLE_LABELS.forEach { (name, label) ->
            Text(stringResource(R.string.import_count, stringResource(label), backup.counts[name] ?: 0))
        }
        RestoreConfirmation(confirmation, { confirmation = it }, busy) {
            container.restoreNotice.value = null
            busy = true
            container.appScope.launch {
                try {
                    container.restore(service, backup)
                    container.restoreNotice.value = R.string.restore_done
                } catch (thrown: Exception) {
                    container.restoreNotice.value = if (thrown.isStorageFull()) R.string.backup_storage else R.string.restore_failed
                } finally {
                    busy = false
                }
            }
        }
    }
    if (busy) Text(stringResource(R.string.backup_progress))
    error?.let { Text(stringResource(it)) }
}

@Composable
internal fun RestoreConfirmation(value: String, onChange: (String) -> Unit, busy: Boolean, onConfirm: () -> Unit) {
    Text(stringResource(R.string.import_replace_hint))
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.import_confirmation)) },
        modifier = Modifier.fillMaxWidth(),
        enabled = !busy,
    )
    val word = stringResource(R.string.import_word)
    Button(enabled = !busy && value == word, onClick = onConfirm) { Text(stringResource(R.string.import_replace)) }
}

private class ImportTooLarge : IOException()
private const val MAX_FILE_BYTES = 210L * 1024 * 1024

private fun Throwable.isStorageFull(): Boolean = generateSequence(this) { it.cause }.any {
    (it is android.system.ErrnoException && it.errno == android.system.OsConstants.ENOSPC) ||
        it.javaClass.simpleName == "SQLiteFullException"
}

private fun BackupProblem.messageResource(): Int = when (this) {
    BackupProblem.NOT_A_BACKUP -> R.string.backup_not
    BackupProblem.TRUNCATED -> R.string.backup_truncated
    BackupProblem.NEWER_VERSION -> R.string.backup_newer
    BackupProblem.WRONG_PASSPHRASE_OR_DAMAGED -> R.string.backup_wrong
    BackupProblem.NOT_ENOUGH_STORAGE -> R.string.backup_storage
    BackupProblem.OVER_LIMIT -> R.string.backup_limit
}

private val TABLE_LABELS = listOf(
    "symptom_tag" to R.string.import_tags,
    "check_in" to R.string.import_checkins,
    "check_in_tag" to R.string.import_checkin_tags,
    "sleep_record" to R.string.import_sleep,
    "medication" to R.string.import_medications,
    "schedule_version" to R.string.import_versions,
    "schedule_time" to R.string.import_times,
    "dose_occurrence" to R.string.import_occurrences,
    "dose_event" to R.string.import_events,
    "checkin_reminder" to R.string.import_reminders,
    "quiet_hours" to R.string.import_quiet,
    "app_settings" to R.string.import_settings,
    "episode" to R.string.import_episodes,
)
