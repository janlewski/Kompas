package app.kompas.platform.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.kompas.App
import app.kompas.R
import app.kompas.core.result.AppError
import app.kompas.core.result.AppResult
import java.time.temporal.ChronoUnit

class MaintenanceWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as App
        return app.container.withRestoreGuard {
            val opened = app.container.ensureOpenUnlocked()
            if (opened !is AppResult.Ok) {
                if (opened is AppResult.Err && opened.error is AppError.KeyLost) {
                    app.container.notifications.postStatus(R.string.key_loss_title)
                }
                return@withRestoreGuard Result.success()
            }
            val cutoff = app.container.clock.instant().minus(PRUNE_DAYS, ChronoUnit.DAYS)
            app.container.alarms.pruneFinishedBefore(cutoff)
            app.container.scheduler.reconcile("daily")
            Result.success()
        }
    }

    private companion object {
        const val PRUNE_DAYS = 14L
    }
}
