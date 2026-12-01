package app.kompas.platform.alarms

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.kompas.App
import app.kompas.R
import app.kompas.core.result.AppResult
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as App
        app.container.appScope.launch {
            try {
                if (app.container.ensureOpen() is AppResult.Ok) {
                    app.container.scheduler.onFired(intent.getStringExtra(AlarmScheduler.EXTRA_ID))
                }
            } finally {
                pending?.finish()
            }
        }
    }
}

class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == null || action !in ACTIONS) return
        val pending = goAsync()
        val app = context.applicationContext as App
        app.container.appScope.launch {
            try {
                if (app.container.ensureOpen() !is AppResult.Ok) return@launch
                app.container.scheduler.reconcile(action)
                if (action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED &&
                    android.os.Build.VERSION.SDK_INT >= 31 &&
                    !context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
                ) {
                    app.container.notifications.postStatus(R.string.notif_exact_revoked)
                }
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        val ACTIONS: Set<String> = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
