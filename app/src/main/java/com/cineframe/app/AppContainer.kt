package com.cineframe.app

import android.content.Context
import android.content.Intent
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.LabStore
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.SettingsStore
import com.cineframe.app.data.TmdbClient
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Hand-rolled dependency container. The app is small enough that a DI
 * framework would add more ceremony than it removes.
 */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    val client = TmdbClient(settings)
    val catalog = CatalogRepository(client, settings)
    val library = LibraryStore(context)
    internal val lab = LabStore(context)

    /** Cold-start and onNewIntent intents, consumed by the nav host. */
    val incomingIntents = MutableStateFlow<Intent?>(null)

    /** True while the player screen is showing — gates PiP entry on Home press. */
    @Volatile var pipEligible: Boolean = false
}
