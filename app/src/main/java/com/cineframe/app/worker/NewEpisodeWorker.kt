package com.cineframe.app.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.cineframe.app.MainActivity
import com.cineframe.app.R
import com.cineframe.app.data.AiringWindow
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.SettingsStore
import com.cineframe.app.data.TmdbClient
import kotlinx.coroutines.CancellationException

/**
 * Periodic check: for series in the user's history, notify once when TMDB
 * reports the next episode has aired.
 */
class NewEpisodeWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        if (!settings.isConfigured) return Result.success()

        val catalog = CatalogRepository(TmdbClient(settings), settings)
        val library = LibraryStore(applicationContext)
        val prefs = applicationContext.getSharedPreferences("cineframe_new_eps", Context.MODE_PRIVATE)
        val notified = prefs.getStringSet("notified", emptySet())?.toMutableSet() ?: mutableSetOf()
        val window = AiringWindow.thisWeek()
        var changed = false

        ensureChannel()

        val canNotify = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        if (!canNotify || !NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return Result.success()
        var networkFailure = false
        for (entry in library.history.value.filter { it.item.isTv }.take(6)) {
            val detail = try { catalog.detail(entry.item) } catch (e: CancellationException) { throw e }
                catch (_: Exception) { networkFailure = true; continue }
            val ne = window.unwatched(detail, entry) ?: continue
            val key = "${entry.item.id}_${ne.season}_${ne.episode}"
            if (key in notified) continue
            if (notifyNewEpisode(entry.item.title, entry.item.id, ne.season, ne.episode, ne.name, key.hashCode())) {
                notified.add(key)
                changed = true
            }
        }

        if (changed) {
            prefs.edit().putStringSet("notified", notified).apply()
        }
        return if (networkFailure && runAttemptCount < 2) Result.retry() else Result.success()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "New episodes",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Alerts when a new episode of a show you watch airs" }
            manager.createNotificationChannel(channel)
        }
    }

    private fun notifyNewEpisode(
        title: String,
        tmdbId: Int,
        season: Int,
        episode: Int,
        episodeName: String?,
        requestCode: Int,
    ): Boolean {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("cineframe://open/player/tv/$tmdbId/$season/$episode")
            setClass(applicationContext, MainActivity::class.java)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = buildString {
            append("S$season E$episode")
            if (!episodeName.isNullOrBlank()) append(" · $episodeName")
            append(" is out now")
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        return try {
            NotificationManagerCompat.from(applicationContext).notify(requestCode, notification)
            true
        } catch (_: SecurityException) {
            // Permission can be revoked while the catalog request is in flight.
            false
        }
    }

    private companion object {
        const val CHANNEL_ID = "new_episodes"
    }
}
