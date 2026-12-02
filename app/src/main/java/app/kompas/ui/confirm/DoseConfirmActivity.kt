package app.kompas.ui.confirm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kompas.App
import app.kompas.R
import app.kompas.core.result.AppResult
import app.kompas.domain.model.AlarmItem
import app.kompas.domain.model.AlarmKind
import app.kompas.domain.model.DoseSource
import app.kompas.domain.model.DoseStatus
import app.kompas.domain.model.ThemePref
import app.kompas.platform.notify.NotificationFactory
import app.kompas.ui.theme.KompasTheme
import kotlinx.coroutines.launch

class DoseConfirmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as App).container
        val action = intent.getStringExtra(NotificationFactory.EXTRA_ACTION)
        val actionId = intent.getStringExtra(NotificationFactory.EXTRA_ACTION_ID).orEmpty()
        val medicationId = intent.getStringExtra(NotificationFactory.EXTRA_MEDICATION_ID).orEmpty()
        val occurrenceId = intent.getStringExtra(NotificationFactory.EXTRA_OCCURRENCE_ID)
        val refId = intent.getStringExtra(NotificationFactory.EXTRA_REF_ID) ?: occurrenceId
        val kind = intent.getStringExtra(NotificationFactory.EXTRA_KIND)?.let { name ->
            runCatching { AlarmKind.valueOf(name) }.getOrNull()
        } ?: AlarmKind.DOSE
        setContent {
            val theme by container.prefs.theme.collectAsStateWithLifecycle(ThemePref.SYSTEM)
            KompasTheme(theme = theme) {
                val scope = rememberCoroutineScope()
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(stringResource(R.string.confirm_body))
                    Button(onClick = {
                        scope.launch {
                            container.withRestoreGuard {
                                if (container.ensureOpenUnlocked() !is AppResult.Ok) return@withRestoreGuard
                                val status = if (action == NotificationFactory.ACTION_TAKEN) {
                                    DoseStatus.TAKEN
                                } else {
                                    DoseStatus.SKIPPED
                                }
                                container.recordDose.record(
                                    actionId = actionId,
                                    medicationId = medicationId,
                                    occurrenceId = occurrenceId,
                                    status = status,
                                    actualAtUtc = container.clock.instant(),
                                    zoneId = container.zones.zoneId(),
                                    actualDoseAmount = null,
                                    actualDoseUnit = null,
                                    snoozeUntilUtc = null,
                                    source = DoseSource.NOTIFICATION,
                                    supersedesEventId = null,
                                )
                                if (!refId.isNullOrBlank()) {
                                    container.notifications.cancel(AlarmItem(kind, refId, silent = false))
                                }
                                finish()
                            }
                        }
                    }) {
                        Text(stringResource(R.string.confirm_dose))
                    }
                    Button(onClick = { finish() }) { Text(stringResource(R.string.action_cancel)) }
                }
            }
        }
    }
}
