package com.cineframe.app

import android.content.Context
import com.cineframe.app.data.CatalogRepository
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.SettingsStore
import com.cineframe.app.data.TmdbClient

/**
 * Hand-rolled dependency container. The app is small enough that a DI
 * framework would add more ceremony than it removes.
 */
class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    val client = TmdbClient(settings)
    val catalog = CatalogRepository(client, settings)
    val library = LibraryStore(context)
}
