package app.kompas

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.kompas.platform.notify.Channels
import app.kompas.platform.work.MaintenanceWorker
import net.zetetic.database.Logger
import net.zetetic.database.NoopTarget
import java.util.concurrent.TimeUnit

class App : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(Log.ERROR).build()

    override fun onCreate() {
        super.onCreate()
        if (!BuildConfig.DEBUG) Logger.setTarget(NoopTarget())
        container = AppContainer(this)
        Channels.ensure(this, includeImportant = false)
        val work = PeriodicWorkRequestBuilder<MaintenanceWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "maintenance",
            ExistingPeriodicWorkPolicy.KEEP,
            work,
        )
        container.start()
    }
}
