package app.kompas.ui.notify

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.kompas.AppContainer
import app.kompas.R
import kotlinx.coroutines.launch

/**
 * Shows the notification rationale, then asks for POST_NOTIFICATIONS.
 * Setup page 3 replaces this once Task 11 lands.
 */
@Composable
fun NotificationPermissionPrompt(container: AppContainer) {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val denied = stringResource(R.string.permission_denied_hint)
    val fix = stringResource(R.string.menu_status)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) {
            scope.launch {
                val result = snackbar.showSnackbar(denied, actionLabel = fix)
                if (result == SnackbarResult.ActionPerformed) {
                    context.startActivity(container.notificationSettings())
                }
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!granted) {
            Text(stringResource(R.string.notif_rationale))
            Button(
                onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.notif_allow))
            }
        }
        SnackbarHost(snackbar)
    }
}
