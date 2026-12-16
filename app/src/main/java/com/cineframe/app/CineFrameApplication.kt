package com.cineframe.app

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cineframe.app.worker.NewEpisodeWorker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CineFrameApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // WorkManager opens its own database on first access. Schedule the
        // periodic episode check off the main thread so cold start never waits
        // on a job that runs hours later.
        background.launch {
            runCatching {
                val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(6, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
                WorkManager.getInstance(this@CineFrameApplication).enqueueUniquePeriodicWork(
                    "new-episodes",
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request,
                )
            }
        }
    }
}
