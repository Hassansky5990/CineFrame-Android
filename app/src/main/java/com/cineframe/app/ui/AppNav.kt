package com.cineframe.app.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.cineframe.app.CineFrameApplication
import com.cineframe.app.ui.browse.BrowseScreen
import com.cineframe.app.ui.browse.BrowseViewModel
import com.cineframe.app.ui.detail.DetailScreen
import com.cineframe.app.ui.detail.DetailViewModel
import com.cineframe.app.ui.home.HomeScreen
import com.cineframe.app.ui.home.HomeViewModel
import com.cineframe.app.ui.library.LibraryScreen
import com.cineframe.app.ui.library.LibraryViewModel
import com.cineframe.app.ui.onboarding.OnboardingScreen
import com.cineframe.app.ui.person.PersonScreen
import com.cineframe.app.ui.person.PersonViewModel
import com.cineframe.app.ui.player.PlayerScreen
import com.cineframe.app.ui.player.PlayerViewModel
import com.cineframe.app.ui.search.SearchScreen
import com.cineframe.app.ui.search.SearchViewModel
import com.cineframe.app.ui.settings.SettingsScreen
import com.cineframe.app.ui.settings.SettingsViewModel
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.Hairline
import com.cineframe.app.ui.theme.Iris
import com.cineframe.app.ui.theme.Surface
import com.cineframe.app.ui.theme.TextMuted

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Program", Icons.Rounded.Home),
    Tab("search", "Search", Icons.Rounded.Search),
    Tab("library", "Library", Icons.Rounded.BookmarkBorder),
)

@Composable
fun CineFrameRoot() {
    val context = LocalContext.current
    val container = (context.applicationContext as CineFrameApplication).container
    val nav = rememberNavController()
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val showBar = tabs.any { it.route == route }

    LaunchedEffect(Unit) {
        container.incomingIntents.collect { intent ->
            if (intent != null) {
                if (intent.data?.scheme == "cineframe") {
                    runCatching { nav.handleDeepLink(intent) }
                }
                container.incomingIntents.value = null
            }
        }
    }

    var online by remember { mutableStateOf(true) }
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        online = cm?.activeNetwork != null
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                online = true
            }

            override fun onLost(network: Network) {
                online = cm?.activeNetwork != null
            }
        }
        cm?.registerDefaultNetworkCallback(callback)
        onDispose {
            runCatching { cm?.unregisterNetworkCallback(callback) }
        }
    }

    Scaffold(
        containerColor = Black,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                if (!online) {
                    OfflineBanner()
                }
                if (showBar) {
                CFBottomBar(current = route) { target ->
                    nav.navigate(target) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = nav,
            startDestination = if (container.settings.isConfigured || container.settings.onboardingDone) "home" else "onboarding",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("onboarding") {
                OnboardingScreen { apiKey, baseUrl ->
                    container.settings.apiKey = apiKey
                    container.settings.apiBaseUrl = baseUrl
                    container.settings.onboardingDone = true
                    nav.navigate("home") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            }

            composable("home") {
                val vm = viewModel<HomeViewModel>(
                    factory = viewModelFactory<HomeViewModel> { HomeViewModel(it.catalog, it.library) }
                )
                val state by vm.state.collectAsStateWithLifecycle()
                HomeScreen(
                    state = state,
                    posterUrl = { container.catalog.posterUrl(it) },
                    backdropUrl = { container.catalog.backdropUrl(it) },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onSeeAll = { route -> nav.navigate("browse/$route") },
                    onPlay = { item ->
                        if (item.isTv) nav.navigate("detail/tv/${item.id}")
                        else nav.navigate("player/movie/${item.id}/1/1")
                    },
                    onResume = { entry ->
                        nav.navigate("player/${entry.item.mediaType}/${entry.item.id}/${entry.season}/${entry.episode}")
                    },
                    onOpenSettings = { nav.navigate("settings") { launchSingleTop = true } },
                    onRetry = vm::load,
                    onRefresh = vm::refresh,
                )
            }

            composable(
                "search",
                deepLinks = listOf(navDeepLink { uriPattern = "cineframe://open/search" }),
            ) {
                val vm = viewModel<SearchViewModel>(
                    factory = viewModelFactory<SearchViewModel> { SearchViewModel(it.catalog, it.library) }
                )
                val state by vm.state.collectAsStateWithLifecycle()
                SearchScreen(
                    state = state,
                    posterUrl = { container.catalog.posterUrl(it) },
                    onQueryChange = vm::onQueryChange,
                    onSubmit = vm::submit,
                    onTypeFilter = vm::onTypeFilter,
                    onUseRecent = vm::useRecent,
                    onClearRecent = vm::clearRecent,
                    onLoadMore = vm::loadMore,
                    onBrowse = { nav.navigate("browse/$it") },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                )
            }

            composable(
                route = "browse/{mode}",
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType },
                ),
            ) { entry ->
                val mode = entry.arguments?.getString("mode") ?: "trending"
                val vm = viewModel<BrowseViewModel>(
                    key = "browse-$mode",
                    factory = viewModelFactory<BrowseViewModel> { BrowseViewModel(it.catalog, mode) },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                BrowseScreen(
                    state = state,
                    posterUrl = { container.catalog.posterUrl(it) },
                    onBack = { nav.popBackStack() },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onSelectGenre = vm::selectGenre,
                    onLoadMore = vm::loadMore,
                    onRetry = vm::retry,
                )
            }

            composable(
                "library",
                deepLinks = listOf(navDeepLink { uriPattern = "cineframe://open/library" }),
            ) {
                val vm = viewModel<LibraryViewModel>(
                    factory = viewModelFactory<LibraryViewModel> { LibraryViewModel(it.library) }
                )
                val state by vm.state.collectAsStateWithLifecycle()
                LibraryScreen(
                    state = state,
                    posterUrl = { container.catalog.posterUrl(it) },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onResume = { entry ->
                        nav.navigate("player/${entry.item.mediaType}/${entry.item.id}/${entry.season}/${entry.episode}")
                    },
                    onRemoveWatchlist = vm::removeWatchlist,
                    onRemoveHistory = vm::removeHistory,
                    onFindTitles = { nav.navigate("search") { popUpTo("home"); launchSingleTop = true; restoreState = true } },
                )
            }

            composable("settings") {
                val vm = viewModel<SettingsViewModel>(
                    factory = viewModelFactory<SettingsViewModel> { SettingsViewModel(it.settings, it.library) }
                )
                val state by vm.state.collectAsStateWithLifecycle()
                SettingsScreen(
                    state = state,
                    onBack = { nav.popBackStack() },
                    onApiKeyChange = vm::onApiKeyChange,
                    onBaseUrlChange = vm::onBaseUrlChange,
                    onSaveApiKey = vm::saveApiKey,
                    onSaveBaseUrl = vm::saveBaseUrl,
                    onToggleAdvanced = vm::toggleAdvanced,
                    onDataSaverChange = vm::setDataSaver,
                    onAutoplayChange = vm::setAutoplayNext,
                    onClearLibrary = vm::clearLibrary,
                )
            }

            composable(
                route = "detail/{type}/{id}",
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("id") { type = NavType.IntType },
                ),
                deepLinks = listOf(navDeepLink { uriPattern = "cineframe://open/detail/{type}/{id}" }),
            ) { entry ->
                val type = entry.arguments?.getString("type") ?: "movie"
                val id = entry.arguments?.getInt("id") ?: 0
                val vm = viewModel<DetailViewModel>(
                    key = "detail-$type-$id",
                    factory = viewModelFactory<DetailViewModel> { DetailViewModel(it.catalog, it.library, type, id) },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                DetailScreen(
                    state = state,
                    posterUrl = { container.catalog.posterUrl(it) },
                    backdropUrl = { container.catalog.backdropUrl(it) },
                    profileUrl = { container.catalog.profileUrl(it) },
                    stillUrl = { container.catalog.stillUrl(it) },
                    onBack = { nav.popBackStack() },
                    onPlay = { season, episode ->
                        nav.navigate("player/$type/$id/$season/$episode")
                    },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onToggleWatchlist = { vm.toggleWatchlist() },
                    onRate = vm::rate,
                    onSelectSeason = vm::selectSeason,
                    onRetryEpisodes = vm::retryEpisodes,
                    onOpenPerson = { personId -> nav.navigate("person/$personId") },
                    onOpenTrailer = { key -> openYouTube(context, key) },
                    onRetry = vm::load,
                )
            }

            composable(
                route = "person/{id}",
                arguments = listOf(
                    navArgument("id") { type = NavType.IntType },
                ),
            ) { entry ->
                val personId = entry.arguments?.getInt("id") ?: 0
                val vm = viewModel<PersonViewModel>(
                    key = "person-$personId",
                    factory = viewModelFactory<PersonViewModel> { PersonViewModel(it.catalog, personId) },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                PersonScreen(
                    state = state,
                    posterUrl = { container.catalog.posterUrl(it) },
                    profileUrl = { container.catalog.profileUrl(it) },
                    onBack = { nav.popBackStack() },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onRetry = vm::load,
                )
            }

            composable(
                route = "player/{type}/{id}/{season}/{episode}",
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("id") { type = NavType.IntType },
                    navArgument("season") { type = NavType.IntType },
                    navArgument("episode") { type = NavType.IntType },
                ),
                deepLinks = listOf(navDeepLink { uriPattern = "cineframe://open/player/{type}/{id}/{season}/{episode}" }),
            ) { entry ->
                val type = entry.arguments?.getString("type") ?: "movie"
                val id = entry.arguments?.getInt("id") ?: 0
                val season = entry.arguments?.getInt("season") ?: 1
                val episode = entry.arguments?.getInt("episode") ?: 1
                val vm = viewModel<PlayerViewModel>(
                    key = "player-$type-$id-$season-$episode",
                    factory = viewModelFactory<PlayerViewModel> { PlayerViewModel(it.catalog, it.library, it.settings, type, id, season, episode, online) },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                LaunchedEffect(online) { vm.setOnline(online) }
                PlayerScreen(
                    state = state,
                    onBack = { nav.popBackStack() },
                    onNextServer = vm::nextServer,
                    onPageFinished = vm::onPageFinished,
                    onWebError = vm::onWebError,
                    onProgress = vm::onProgress,
                    onHeartbeat = vm::onHeartbeat,
                    onPlaybackEnded = vm::onPlaybackEnded,
                    onRetry = vm::retry,
                    onOpenProviderSheet = vm::openProviderSheet,
                    onCloseProviderSheet = vm::closeProviderSheet,
                    onSwitchProvider = vm::switchProvider,
                    onRunDiagnostics = vm::runDiagnostics,
                    onNextEpisode = vm::nextEpisode,
                    onPreviousEpisode = vm::previousEpisode,
                    onSaveProgress = vm::saveProgressNow,
                )
            }
        }
    }
}

@Composable
private fun CFBottomBar(current: String?, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Surface).navigationBarsPadding()) {
        HorizontalDivider(color = Hairline)
        Row(
            Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val active = current == tab.route
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .selectable(selected = active, role = Role.Tab) { if (!active) onSelect(tab.route) }
                        .heightIn(min = 54.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            tab.icon,
                            contentDescription = null,
                            tint = if (active) Iris else TextMuted,
                            modifier = Modifier.size(19.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            tab.label,
                            color = if (active) Iris else TextMuted,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Surface)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Iris)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "You're offline",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun openYouTube(context: Context, key: String) {
    val uri = Uri.parse("https://www.youtube.com/watch?v=$key")
    val appIntent = Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.youtube")
    runCatching { context.startActivity(appIntent) }
        .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } }
}
