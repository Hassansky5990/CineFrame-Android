package com.cineframe.app

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cineframe.app.worker.NewEpisodeWorker
import java.util.concurrent.TimeUnit

class CineFrameApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        runCatching {
            val request = PeriodicWorkRequestBuilder<NewEpisodeWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "new-episodes",
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }
    }
}
