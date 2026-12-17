package com.cineframe.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.cineframe.app.MainActivity
import com.cineframe.app.data.AudioTrack
import com.cineframe.app.data.LabTarget
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.browse.BrowseScreen
import com.cineframe.app.ui.browse.BrowseViewModel
import com.cineframe.app.ui.detail.DetailScreen
import com.cineframe.app.ui.detail.DetailViewModel
import com.cineframe.app.ui.home.HomeScreen
import com.cineframe.app.ui.home.HomeViewModel
import com.cineframe.app.ui.lab.ServerLabScreen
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
import com.cineframe.app.ui.theme.*

@Composable
fun CineFrameRoot() {
    val context = LocalContext.current
    val container = (context.applicationContext as CineFrameApplication).container
    val nav = rememberNavController()
    val tabs = remember(nav) {
        MainTabNavigation(currentRoute = { nav.currentDestination?.route }) { target ->
            nav.navigate(target.route) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val backStackEntry by nav.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val selectedTab = MainTab.entries.firstOrNull { it.route == route }
    val tabRoutes = remember { MainTab.entries.mapTo(mutableSetOf<String?>()) { it.route } }
    val hideForKeyboard = selectedTab == MainTab.Search && WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val inPlayer = route?.startsWith("player/") == true
    SystemBarTone(inPlayer)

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
        containerColor = if (inPlayer) Stage else CanvasColor,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                if (!online) {
                    if (inPlayer) AuditoriumTheme { OfflineBanner() } else OfflineBanner()
                }
                if (selectedTab != null && !hideForKeyboard) {
                    CinemaTabBar(selectedTab, onSelect = tabs::open)
                }
            }
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding).then(if (inPlayer) Modifier else
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))), contentAlignment = Alignment.TopCenter) {
        NavHost(
            navController = nav,
            startDestination = if (container.settings.onboardingDone) "home" else "onboarding",
            modifier = Modifier.then(if (inPlayer) Modifier else Modifier.widthIn(max = 960.dp))
                .fillMaxSize().then(if (selectedTab == null && !inPlayer) Modifier.navigationBarsPadding() else Modifier),
            enterTransition = {
                if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) EnterTransition.None
                else fadeIn(tween(180))
            },
            exitTransition = {
                if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) ExitTransition.None
                else fadeOut(tween(160))
            },
            popEnterTransition = {
                if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) EnterTransition.None
                else fadeIn(tween(180))
            },
            popExitTransition = {
                if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) ExitTransition.None
                else fadeOut(tween(160))
            },
        ) {
            composable("onboarding") {
                val activity = context.findMainActivity()
                OnboardingScreen(keyReady = container.settings.isConfigured) { apiKey, baseUrl, tastes ->
                    if (apiKey.isNotBlank()) container.settings.apiKey = apiKey
                    if (baseUrl.isNotBlank()) container.settings.apiBaseUrl = baseUrl
                    container.settings.tastes = tastes
                    container.settings.onboardingDone = true
                    activity?.maybeRequestNotificationPermission()
                    nav.navigate("home") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            }

            composable("home") {
                val vm = viewModel<HomeViewModel>(
                    factory = viewModelFactory<HomeViewModel> { HomeViewModel(it.catalog, it.library, it.settings) }
                )
                val state by vm.state.collectAsStateWithLifecycle()
                HomeScreen(
                    state = state,
                    tabRetaps = tabs.retapsFor(MainTab.Discover),
                    posterUrl = { container.catalog.posterUrl(it) },
                    backdropUrl = { container.catalog.backdropUrl(it) },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onSeeAll = { route -> nav.navigate("browse/$route") },
                    onPlay = { item ->
                        if (item.isTv) nav.navigate("detail/tv/${item.id}?episodes=true")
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
                    tabRetaps = tabs.retapsFor(MainTab.Search),
                    posterUrl = { container.catalog.posterUrl(it) },
                    onQueryChange = vm::onQueryChange,
                    onSubmit = vm::submit,
                    onTypeFilter = vm::onTypeFilter,
                    onUseRecent = vm::useRecent,
                    onClearRecent = vm::clearRecent,
                    onLoadMore = vm::loadMore,
                    onBrowse = { nav.navigate("browse/$it") },
                    onOpenResult = { item, query ->
                        vm.rememberSearch(query)
                        nav.navigate("detail/${item.mediaType}/${item.id}")
                    },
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
                    mode = mode,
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
                    tabRetaps = tabs.retapsFor(MainTab.Library),
                    posterUrl = { container.catalog.posterUrl(it) },
                    onOpenDetail = { nav.navigate("detail/${it.mediaType}/${it.id}") },
                    onResume = { entry ->
                        nav.navigate("player/${entry.item.mediaType}/${entry.item.id}/${entry.season}/${entry.episode}")
                    },
                    onRemoveWatchlist = vm::removeWatchlist,
                    onRemoveHistory = vm::removeHistory,
                    onFindTitles = { tabs.open(MainTab.Search) },
                )
            }

            composable("settings") {
                val vm = viewModel<SettingsViewModel>(
                    factory = viewModelFactory<SettingsViewModel> { SettingsViewModel(it.settings, it.library, it.lab) }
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
                    onOpenLab = { nav.navigate("lab") { launchSingleTop = true } },
                    onClearLibrary = vm::clearLibrary,
                    onExportBackup = vm::exportBackup,
                    onRestoreBackup = vm::restoreBackup,
                    onBackupSaved = vm::backupSaved,
                    onBackupFailed = vm::backupFailed,
                )
            }

            composable(
                route = "lab?type={type}&id={id}&title={title}&season={season}&episode={episode}&genres={genres}&audio={audio}",
                arguments = listOf(
                    navArgument("type") { defaultValue = "" },
                    navArgument("id") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("title") { defaultValue = "" },
                    navArgument("season") { type = NavType.IntType; defaultValue = 1 },
                    navArgument("episode") { type = NavType.IntType; defaultValue = 1 },
                    navArgument("genres") { defaultValue = "" },
                    navArgument("audio") { defaultValue = "" },
                ),
            ) { entry ->
                val type = entry.arguments?.getString("type").orEmpty()
                val id = entry.arguments?.getInt("id") ?: -1
                val title = entry.arguments?.getString("title").orEmpty()
                val season = entry.arguments?.getInt("season") ?: 1
                val episode = entry.arguments?.getInt("episode") ?: 1
                val audio = AudioTrack.fromKey(entry.arguments?.getString("audio"))
                val genres = remember(entry) {
                    entry.arguments?.getString("genres").orEmpty().split(',')
                        .mapNotNull { it.trim().toIntOrNull() }
                }
                val titleTarget = if (id > 0 && title.isNotBlank()) {
                    LabTarget.title(
                        MediaItem(
                            id = id,
                            mediaType = type.ifBlank { "movie" },
                            title = title,
                            genreIds = genres,
                        ),
                        season,
                        episode,
                        audio,
                    )
                } else null
                val reports by container.lab.reports.collectAsStateWithLifecycle()
                ServerLabScreen(
                    reports = reports,
                    online = online,
                    library = container.library,
                    store = container.lab,
                    titleTarget = titleTarget,
                    onBack = { nav.popBackStack() },
                )
            }

            composable(
                route = "detail/{type}/{id}?episodes={episodes}",
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("id") { type = NavType.IntType },
                    navArgument("episodes") { type = NavType.BoolType; defaultValue = false },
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
                    openEpisodes = entry.arguments?.getBoolean("episodes") == true,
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
                AuditoriumTheme { PlayerScreen(
                    state = state,
                    onBack = { nav.popBackStack() },
                    onNextServer = vm::nextServer,
                    onPageFinished = vm::onPageFinished,
                    onWebError = vm::onWebError,
                    onProgress = vm::onProgress,
                    onHeartbeat = vm::onHeartbeat,
                    onPlaybackStarted = vm::onPlaybackStarted,
                    onPlaybackEnded = vm::onPlaybackEnded,
                    onRetry = vm::retry,
                    onOpenProviderSheet = vm::openProviderSheet,
                    onCloseProviderSheet = vm::closeProviderSheet,
                    onSwitchProvider = vm::switchProvider,
                    onSelectAudio = vm::selectAudio,
                    onSelectSubtitle = vm::selectSubtitle,
                    onPlayTrack = vm::playServer,
                    onRunDiagnostics = vm::runDiagnostics,
                    onTestTitle = {
                        vm.pauseForLab()
                        state.item?.let { item ->
                            nav.navigate(
                                "lab?type=${item.mediaType}&id=${item.id}" +
                                    "&title=${Uri.encode(item.title)}" +
                                    "&season=${state.season}&episode=${state.episode}" +
                                    "&genres=${item.genreIds.joinToString(",")}" +
                                    "&audio=${state.audio.key}"
                            ) { launchSingleTop = true }
                        }
                    },
                    onNextEpisode = vm::nextEpisode,
                    onPreviousEpisode = vm::previousEpisode,
                    onSaveProgress = vm::saveProgressNow,
                    onSetSleepMinutes = vm::setSleepMinutes,
                ) }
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
            .background(SurfaceHigh)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Accent)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "You're offline",
                color = TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun Context.findMainActivity(): MainActivity? =
    generateSequence<Context>(this) { (it as? ContextWrapper)?.baseContext }
        .filterIsInstance<MainActivity>()
        .firstOrNull()

private fun openYouTube(context: Context, key: String) {
    val uri = Uri.parse("https://www.youtube.com/watch?v=$key")
    val appIntent = Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.youtube")
    runCatching { context.startActivity(appIntent) }
        .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } }
}
