package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.FeedCategory
import com.example.data.model.VideoItem
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.CreateCustomFeedDialog
import com.example.ui.components.CreateFolderGroupDialog
import com.example.ui.components.DanmakuSettingsDialog
import com.example.ui.components.FloatingOverlayPlayer
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.MonotubeBottomNavBar
import com.example.ui.components.MoreMenuBottomSheet
import com.example.ui.components.PlaybackQueueSheet
import com.example.ui.components.QuickInstanceSwitcherSheet
import com.example.ui.components.SaveToPlaylistSheet
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.UploadAlertsSheet
import com.example.ui.components.VideoMoreOptionsSheet
import com.example.ui.components.WatchPlayerOverlay
import com.example.ui.navigation.ChannelRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.LibraryRoute
import com.example.ui.navigation.PlaylistRoute
import com.example.ui.navigation.SearchRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.ShortsRoute
import com.example.ui.navigation.SubsRoute
import com.example.ui.screens.ChannelDetailScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.theme.FreeTubeTheme
import com.example.ui.viewmodel.ChannelViewModel
import com.example.ui.viewmodel.FeedFilterSelection
import com.example.ui.viewmodel.FeedViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.PlayerViewModel
import com.example.ui.viewmodel.SearchViewModel
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var shouldAutoEnterPip = false
    private var isInPipModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            addOnPictureInPictureModeChangedListener(
                Consumer { info ->
                    isInPipModeState = info.isInPictureInPictureMode
                }
            )
        }

        setContent {
            FreeTubeAppRoot(
                isInPipMode = isInPipModeState,
                onPipEligibilityChanged = { eligible ->
                    shouldAutoEnterPip = eligible
                }
            )
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (shouldAutoEnterPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun FreeTubeAppRoot(
    isInPipMode: Boolean = false,
    onPipEligibilityChanged: (Boolean) -> Unit = {},
    playerViewModel: PlayerViewModel = viewModel(),
    feedViewModel: FeedViewModel = viewModel(),
    searchViewModel: SearchViewModel = viewModel(),
    libraryViewModel: LibraryViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val feedState by feedViewModel.uiState.collectAsStateWithLifecycle()
    val folderGroups by feedViewModel.folderGroups.collectAsStateWithLifecycle()
    val customFeeds by feedViewModel.customFeeds.collectAsStateWithLifecycle()
    val subscriptions by feedViewModel.subscriptions.collectAsStateWithLifecycle()
    val sortedSubscriptions by libraryViewModel.sortedSubscriptions.collectAsStateWithLifecycle()
    val subSortOrder by libraryViewModel.subscriptionSortOrder.collectAsStateWithLifecycle()
    val showInactiveOnly by libraryViewModel.showInactiveOnly.collectAsStateWithLifecycle()
    val isRefreshingSubsActivity by libraryViewModel.isRefreshingSubsActivity.collectAsStateWithLifecycle()
    val playlists by feedViewModel.playlistsWithItems.collectAsStateWithLifecycle()
    val favoriteVideoIds by feedViewModel.favoriteVideoIds.collectAsStateWithLifecycle()
    val savedVideoIds by feedViewModel.savedVideoIds.collectAsStateWithLifecycle()
    val instances by settingsViewModel.instances.collectAsStateWithLifecycle()
    val cacheSizeLabel by settingsViewModel.cacheSizeLabel.collectAsStateWithLifecycle()

    val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by searchViewModel.recentSearches.collectAsStateWithLifecycle()
    val subscribedIds by searchViewModel.subscribedChannelIds.collectAsStateWithLifecycle()

    val watchHistory by libraryViewModel.watchHistory.collectAsStateWithLifecycle()
    val groupsWithChannels by libraryViewModel.groupsWithChannels.collectAsStateWithLifecycle()
    val isProbing by settingsViewModel.isProbingInstances.collectAsStateWithLifecycle()
    val statusBanner by settingsViewModel.statusBanner.collectAsStateWithLifecycle()

    var showInstanceSheet by remember { mutableStateOf(false) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var showMoreMenuSheet by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var showCreateCustomFeedDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showDanmakuSettingsDialog by remember { mutableStateOf(false) }
    var bookmarkTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    var moreOptionsTargetVideo by remember { mutableStateOf<VideoItem?>(null) }

    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {}

    LaunchedEffect(playerState.activeVideo?.videoId, preferences.backgroundPlayEnabled) {
        if (preferences.backgroundPlayEnabled &&
            playerState.activeVideo != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    SideEffect {
        val eligible = preferences.backgroundPlayEnabled &&
            preferences.floatingOverlayEnabled &&
            playerState.activeVideo != null &&
            playerState.isPlaying &&
            !playerState.usePrivacyEmbedFallback &&
            !playerState.isInAppFloatingOverlay
        onPipEligibilityChanged(eligible)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val homeLabel = stringResource(R.string.nav_home)
    val subsLabel = stringResource(R.string.nav_subscriptions)
    val libraryLabel = stringResource(R.string.nav_library)
    val settingsLabel = stringResource(R.string.nav_settings)

    val topDestinations = remember(preferences.hideExploreTab, homeLabel, subsLabel, libraryLabel, settingsLabel) {
        buildList {
            if (!preferences.hideExploreTab) {
                add(TopLevelDestination(HomeRoute, homeLabel, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"))
                add(TopLevelDestination(SearchRoute, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"))
            }
            add(TopLevelDestination(SubsRoute, subsLabel, Icons.Filled.Subscriptions, Icons.Outlined.Subscriptions, "nav_subs"))
            add(TopLevelDestination(LibraryRoute, libraryLabel, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_library"))
            add(TopLevelDestination(SettingsRoute, settingsLabel, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings"))
        }
    }

    LaunchedEffect(preferences.hideExploreTab) {
        if (preferences.hideExploreTab && currentDestination?.hasRoute(HomeRoute::class) == true) {
            feedViewModel.selectFilter(FeedFilterSelection.Category(FeedCategory.SUBS))
            navController.navigate(SubsRoute) {
                popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
            }
        }
    }

    val isHomeSelected = currentDestination?.hasRoute(HomeRoute::class) == true
    val isExploreSelected = currentDestination?.hasRoute(SearchRoute::class) == true
    val isSubsSelected = currentDestination?.hasRoute(SubsRoute::class) == true
    val isLibrarySelected = currentDestination?.hasRoute(LibraryRoute::class) == true
    val isSettingsSelected = currentDestination?.hasRoute(SettingsRoute::class) == true
    val isShortsSelected = currentDestination?.hasRoute(ShortsRoute::class) == true

    val showBottomBar = !isInPipMode && (isHomeSelected || isExploreSelected || isSubsSelected || isLibrarySelected)
    val isWideTopLevel = !isInPipMode && (showBottomBar || isSettingsSelected)

    fun navigateTopLevel(route: Any) {
        if (route is SubsRoute) {
            feedViewModel.selectFilter(FeedFilterSelection.Category(FeedCategory.SUBS))
        } else if (route is HomeRoute && feedState.selectedFilter == FeedFilterSelection.Category(FeedCategory.SUBS)) {
            feedViewModel.selectFilter(FeedFilterSelection.Category(FeedCategory.HOME))
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    FreeTubeTheme(
        themeMode = preferences.themeMode,
        accentColorArgb = preferences.accentColorArgb,
        dynamicColor = preferences.dynamicColor
    ) {
        val baseDensity = LocalDensity.current
        val scaledDensity = remember(baseDensity, preferences.uiScale) {
            Density(
                density = baseDensity.density * preferences.uiScale.coerceIn(0.85f, 1.20f),
                fontScale = baseDensity.fontScale
            )
        }

        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 700.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!isWideScreen && !isInPipMode) {
                            val hasMiniPlayer = playerState.activeVideo != null &&
                                !playerState.isExpanded &&
                                !playerState.isInAppFloatingOverlay &&
                                !isShortsSelected
                            if (hasMiniPlayer || showBottomBar) {
                                Column {
                                    if (hasMiniPlayer) {
                                        MiniPlayerBar(
                                            playerState = playerState,
                                            progressFlow = playerViewModel.progressState,
                                            onExpand = { playerViewModel.expandPlayer() },
                                            onPlayPause = { playerViewModel.togglePlayPause() },
                                            onClose = { playerViewModel.closePlayer() },
                                            modifier = if (showBottomBar) Modifier else Modifier.navigationBarsPadding()
                                        )
                                    }
                                    if (showBottomBar) {
                                        MonotubeBottomNavBar(
                                            isHomeSelected = isHomeSelected,
                                            isExploreSelected = isExploreSelected,
                                            isSubsSelected = isSubsSelected,
                                            isLibrarySelected = isLibrarySelected,
                                            hideExplore = preferences.hideExploreTab,
                                            onSelectRoute = { route -> navigateTopLevel(route) },
                                            onCenterCreateClick = { showMoreMenuSheet = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isWideScreen && isWideTopLevel) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.background) {
                                topDestinations.forEach { dest ->
                                    val selected = when (dest.route) {
                                        is HomeRoute -> isHomeSelected
                                        is SearchRoute -> isExploreSelected
                                        is SubsRoute -> isSubsSelected
                                        is LibraryRoute -> isLibrarySelected
                                        is SettingsRoute -> isSettingsSelected
                                        else -> false
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.tag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.weight(1f)) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = if (preferences.hideExploreTab) SubsRoute else HomeRoute,
                                        enterTransition = {
                                            slideIntoContainer(
                                                AnimatedContentTransitionScope.SlideDirection.Start,
                                                tween(220)
                                            ) + fadeIn(tween(200))
                                        },
                                        exitTransition = {
                                            fadeOut(tween(160))
                                        },
                                        popEnterTransition = {
                                            fadeIn(tween(200))
                                        },
                                        popExitTransition = {
                                            slideOutOfContainer(
                                                AnimatedContentTransitionScope.SlideDirection.End,
                                                tween(220)
                                            ) + fadeOut(tween(180))
                                        }
                                    ) {
                                        composable<HomeRoute> {
                                            HomeFeedScreen(
                                                feedState = feedState,
                                                preferences = preferences,
                                                folderGroups = folderGroups,
                                                customFeeds = customFeeds,
                                                subscriptions = subscriptions,
                                                favoriteVideoIds = favoriteVideoIds,
                                                savedVideoIds = savedVideoIds,
                                                subsOnlyMode = false,
                                                onSelectFilter = { feedViewModel.selectFilter(it) },
                                                onRefresh = { feedViewModel.refreshFeed(forceRefresh = true) },
                                                onSwitchInstanceAndRetry = { feedViewModel.switchToNextHealthyInstanceAndRetry() },
                                                onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                                                onOpenAlertsSheet = { showAlertsSheet = true },
                                                onOpenSearch = { navigateTopLevel(SearchRoute) },
                                                onOpenShorts = { navController.navigate(ShortsRoute) { launchSingleTop = true } },
                                                onOpenCreateCustomFeed = { showCreateCustomFeedDialog = true },
                                                onOpenCreateGroup = { showCreateGroupDialog = true },
                                                onVideoClick = { video ->
                                                    playerViewModel.playVideo(video, feedState.videos)
                                                },
                                                onChannelClick = { channelId ->
                                                    navController.navigate(ChannelRoute(channelId))
                                                },
                                                onLikeClick = { video -> feedViewModel.toggleFavorite(video) },
                                                onCommentsClick = { video -> feedViewModel.openCommentsSheet(video) },
                                                onBookmarkClick = { video -> bookmarkTargetVideo = video },
                                                onMoreClick = { video -> moreOptionsTargetVideo = video }
                                            )
                                        }

                                        composable<SubsRoute> {
                                            LaunchedEffect(Unit) {
                                                if (feedState.selectedFilter !is FeedFilterSelection.FolderGroup &&
                                                    feedState.selectedFilter !is FeedFilterSelection.CustomFeed &&
                                                    feedState.selectedFilter != FeedFilterSelection.Category(FeedCategory.SUBS)
                                                ) {
                                                    feedViewModel.selectFilter(FeedFilterSelection.Category(FeedCategory.SUBS))
                                                }
                                            }
                                            HomeFeedScreen(
                                                feedState = feedState,
                                                preferences = preferences,
                                                folderGroups = folderGroups,
                                                customFeeds = customFeeds,
                                                subscriptions = subscriptions,
                                                favoriteVideoIds = favoriteVideoIds,
                                                savedVideoIds = savedVideoIds,
                                                subsOnlyMode = true,
                                                onSelectFilter = { feedViewModel.selectFilter(it) },
                                                onRefresh = { feedViewModel.refreshFeed(forceRefresh = true) },
                                                onSwitchInstanceAndRetry = { feedViewModel.switchToNextHealthyInstanceAndRetry() },
                                                onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                                                onOpenAlertsSheet = { showAlertsSheet = true },
                                                onOpenSearch = { navigateTopLevel(SearchRoute) },
                                                onOpenShorts = { navController.navigate(ShortsRoute) { launchSingleTop = true } },
                                                onOpenCreateCustomFeed = { showCreateCustomFeedDialog = true },
                                                onOpenCreateGroup = { showCreateGroupDialog = true },
                                                onVideoClick = { video ->
                                                    playerViewModel.playVideo(video, feedState.videos)
                                                },
                                                onChannelClick = { channelId ->
                                                    navController.navigate(ChannelRoute(channelId))
                                                },
                                                onLikeClick = { video -> feedViewModel.toggleFavorite(video) },
                                                onCommentsClick = { video -> feedViewModel.openCommentsSheet(video) },
                                                onBookmarkClick = { video -> bookmarkTargetVideo = video },
                                                onMoreClick = { video -> moreOptionsTargetVideo = video }
                                            )
                                        }

                                        composable<ShortsRoute> {
                                            ShortsScreen(
                                                exoPlayer = playerViewModel.exoPlayer,
                                                playerState = playerState,
                                                favoriteVideoIds = favoriteVideoIds,
                                                hideShortsEnabled = preferences.hideShorts,
                                                onLoadShorts = { force -> playerViewModel.loadShortsFeed(force) },
                                                onPlayShort = { video, queue ->
                                                    playerViewModel.playVideo(video, queue, openExpanded = false)
                                                },
                                                onPlayPause = { playerViewModel.togglePlayPause() },
                                                onToggleFavorite = { video -> feedViewModel.toggleFavorite(video) },
                                                onOpenComments = { video -> feedViewModel.openCommentsSheet(video) },
                                                onAddToQueue = { video ->
                                                    playerViewModel.addToQueue(video)
                                                    scope.launch { snackbarHostState.showSnackbar("Added Short to queue") }
                                                },
                                                onOpenChannel = { chId -> navController.navigate(ChannelRoute(chId)) },
                                                onShare = { video ->
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_SUBJECT, video.title)
                                                        putExtra(Intent.EXTRA_TEXT, "https://www.youtube.com/shorts/${video.videoId}")
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, "Share Short"))
                                                },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }

                                        composable<LibraryRoute> {
                                            LibraryScreen(
                                                watchHistory = watchHistory,
                                                playlists = playlists,
                                                subscriptions = sortedSubscriptions,
                                                allSubscriptions = subscriptions,
                                                groupsWithChannels = groupsWithChannels,
                                                customFeeds = customFeeds,
                                                subscriptionSortOrder = subSortOrder,
                                                showInactiveOnly = showInactiveOnly,
                                                isRefreshingSubsActivity = isRefreshingSubsActivity,
                                                onSetSubscriptionSortOrder = { libraryViewModel.setSubscriptionSortOrder(it) },
                                                onSetShowInactiveOnly = { libraryViewModel.setShowInactiveOnly(it) },
                                                onRefreshSubsActivity = { libraryViewModel.refreshSubscriptionsActivity() },
                                                onCreateCustomFeed = { n, kw, ids -> feedViewModel.createCustomFeed(n, kw, ids) },
                                                onDeleteCustomFeed = { feedViewModel.deleteCustomFeed(it) },
                                                onOpenSearch = { navigateTopLevel(SearchRoute) },
                                                onPlayVideo = { video -> playerViewModel.playVideo(video) },
                                                onRemoveHistoryItem = { libraryViewModel.removeHistoryItem(it) },
                                                onClearHistory = { libraryViewModel.clearWatchHistory() },
                                                onOpenPlaylist = { id -> navController.navigate(PlaylistRoute(id)) },
                                                onCreatePlaylist = { libraryViewModel.createPlaylist(it) },
                                                onDeletePlaylist = { libraryViewModel.deletePlaylist(it) },
                                                onCreateGroup = { libraryViewModel.createFolderGroup(it) },
                                                onDeleteGroup = { libraryViewModel.deleteFolderGroup(it) },
                                                onAssignChannelToGroup = { ch, gr, assign ->
                                                    libraryViewModel.assignChannelToGroup(ch, gr, assign)
                                                },
                                                onOpenChannel = { chId -> navController.navigate(ChannelRoute(chId)) },
                                                onUnsubscribe = { libraryViewModel.unsubscribe(it) },
                                                historyConverter = { libraryViewModel.historyEntityToVideoItem(it) },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }

                                        composable<SettingsRoute> {
                                            SettingsScreen(
                                                preferences = preferences,
                                                instances = instances,
                                                isProbingInstances = isProbing,
                                                cacheSizeLabel = cacheSizeLabel,
                                                statusBanner = statusBanner,
                                                onDismissBanner = { settingsViewModel.clearStatusBanner() },
                                                onSelectInstance = { settingsViewModel.selectInstance(it) },
                                                onAddCustomInstance = { url, label, engine ->
                                                    settingsViewModel.addCustomInstance(url, label, engine)
                                                },
                                                onDeleteCustomInstance = { settingsViewModel.deleteCustomInstance(it) },
                                                onProbeAllInstances = { settingsViewModel.probeAllInstances() },
                                                onSetThemeMode = { settingsViewModel.setThemeMode(it) },
                                                onSetAccentColorArgb = { settingsViewModel.setAccentColorArgb(it) },
                                                onSetDynamicColor = { settingsViewModel.setDynamicColor(it) },
                                                onSetUiScale = { settingsViewModel.setUiScale(it) },
                                                onSetRegionCode = { settingsViewModel.setRegionCode(it) },
                                                onSetBackgroundPlay = { settingsViewModel.setBackgroundPlayEnabled(it) },
                                                onSetFloatingOverlay = { settingsViewModel.setFloatingOverlayEnabled(it) },
                                                onSetAudioOnly = { settingsViewModel.setAudioOnlyMode(it) },
                                                onSetAmbientMode = { settingsViewModel.setAmbientModeEnabled(it) },
                                                onSetDanmakuEnabled = { settingsViewModel.setDanmakuEnabled(it) },
                                                onSetDanmakuOpacity = { settingsViewModel.setDanmakuOpacity(it) },
                                                onSetDanmakuSpeed = { settingsViewModel.setDanmakuSpeed(it) },
                                                onSetCustomPlayMode = { settingsViewModel.setCustomPlayMode(it) },
                                                onClearCache = { hideShorts -> settingsViewModel.clearStorageCache(hideShorts) },
                                                onSetHideShorts = { settingsViewModel.setHideShorts(it) },
                                                onSetHideComments = { settingsViewModel.setHideComments(it) },
                                                onSetHideRelated = { settingsViewModel.setHideRelatedVideos(it) },
                                                onSetHideCounts = { settingsViewModel.setHideCounts(it) },
                                                onSetHideExplore = { settingsViewModel.setHideExploreTab(it) },
                                                onSetPauseHistory = { settingsViewModel.setPauseWatchHistory(it) },
                                                onSetSponsorBlockEnabled = { settingsViewModel.setSponsorBlockEnabled(it) },
                                                onSetSponsorCategoryRule = { cat, act ->
                                                    settingsViewModel.setSponsorCategoryRule(cat, act)
                                                },
                                                onSetPreferredQuality = { settingsViewModel.setPreferredQuality(it) },
                                                onExportBackupUri = { settingsViewModel.exportBackupToUri(it) },
                                                onImportBackupUri = { settingsViewModel.importBackupFromUri(it) },
                                                onBack = { navController.popBackStack() }
                                            )
                                        }

                                        composable<SearchRoute> {
                                            SearchScreen(
                                                searchState = searchState,
                                                recentSearches = recentSearches,
                                                subscribedChannelIds = subscribedIds,
                                                favoriteVideoIds = favoriteVideoIds,
                                                savedVideoIds = savedVideoIds,
                                                preferences = preferences,
                                                onBack = { navigateTopLevel(if (preferences.hideExploreTab) SubsRoute else HomeRoute) },
                                                onQueryChange = { searchViewModel.onQueryChange(it) },
                                                onExecuteSearch = { searchViewModel.executeSearch(it) },
                                                onSelectFilter = { searchViewModel.selectFilter(it) },
                                                onSelectExploreTab = { searchViewModel.selectExploreTab(it) },
                                                onSetSortOrder = { searchViewModel.setSortOrder(it) },
                                                onSetDateFilter = { searchViewModel.setDateFilter(it) },
                                                onOpenInstanceSheet = { showInstanceSheet = true },
                                                onDeleteRecentSearch = { searchViewModel.deleteRecentSearch(it) },
                                                onClearRecentSearches = { searchViewModel.clearRecentSearches() },
                                                onToggleSubscribeChannel = { searchViewModel.toggleChannelSubscription(it) },
                                                onVideoClick = { video ->
                                                    val q = if (searchState.hasSearched) searchState.videos else searchState.exploreVideos
                                                    playerViewModel.playVideo(video, q)
                                                },
                                                onChannelClick = { chId -> navController.navigate(ChannelRoute(chId)) },
                                                onMoreClick = { moreOptionsTargetVideo = it }
                                            )
                                        }

                                        composable<ChannelRoute> { backStackEntry ->
                                            val route = backStackEntry.toRoute<ChannelRoute>()
                                            val channelVm: ChannelViewModel = viewModel()
                                            ChannelDetailScreen(
                                                channelId = route.channelId,
                                                channelViewModel = channelVm,
                                                preferences = preferences,
                                                favoriteVideoIds = favoriteVideoIds,
                                                savedVideoIds = savedVideoIds,
                                                onBack = { navController.popBackStack() },
                                                onVideoClick = { video -> playerViewModel.playVideo(video) },
                                                onLikeClick = { feedViewModel.toggleFavorite(it) },
                                                onCommentsClick = { feedViewModel.openCommentsSheet(it) },
                                                onBookmarkClick = { bookmarkTargetVideo = it },
                                                onMoreClick = { moreOptionsTargetVideo = it }
                                            )
                                        }

                                        composable<PlaylistRoute> { backStackEntry ->
                                            val route = backStackEntry.toRoute<PlaylistRoute>()
                                            PlaylistDetailScreen(
                                                playlistId = route.playlistId,
                                                libraryViewModel = libraryViewModel,
                                                hideCounts = preferences.hideCounts,
                                                onBack = { navController.popBackStack() },
                                                onPlayVideos = { video, queue ->
                                                    playerViewModel.playVideo(video, queue)
                                                }
                                            )
                                        }
                                    }
                                }

                                if (isWideScreen &&
                                    !isInPipMode &&
                                    playerState.activeVideo != null &&
                                    !playerState.isExpanded &&
                                    !playerState.isInAppFloatingOverlay &&
                                    !isShortsSelected
                                ) {
                                    MiniPlayerBar(
                                        playerState = playerState,
                                        progressFlow = playerViewModel.progressState,
                                        onExpand = { playerViewModel.expandPlayer() },
                                        onPlayPause = { playerViewModel.togglePlayPause() },
                                        onClose = { playerViewModel.closePlayer() }
                                    )
                                }
                            }
                        }
                    }
                }

                // In-app draggable Floating Overlay Player
                if (playerState.activeVideo != null &&
                    !playerState.isExpanded &&
                    playerState.isInAppFloatingOverlay &&
                    !isInPipMode
                ) {
                    FloatingOverlayPlayer(
                        exoPlayer = playerViewModel.exoPlayer,
                        playerState = playerState,
                        audioOnlyMode = preferences.audioOnlyMode,
                        onExpand = { playerViewModel.expandPlayer() },
                        onPlayPause = { playerViewModel.togglePlayPause() },
                        onClose = { playerViewModel.dismissInAppFloatingOverlay() }
                    )
                }

                // Persistent Watch Player Overlay (also hosts clean full-viewport PiP surface)
                if (playerState.activeVideo != null) {
                    val shouldShowOverlay = playerState.isExpanded || isInPipMode
                    val expandProgress by animateFloatAsState(
                        targetValue = if (shouldShowOverlay) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "player_expand_progress"
                    )
                    if (shouldShowOverlay || expandProgress > 0.02f) {
                        val activeId = playerState.activeVideo?.videoId.orEmpty()
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = if (isInPipMode) 1f else expandProgress.coerceIn(0f, 1f)
                                    translationY = if (isInPipMode) 0f else (1f - expandProgress) * size.height * 0.35f
                                }
                        ) {
                            WatchPlayerOverlay(
                                exoPlayer = playerViewModel.exoPlayer,
                                playerState = playerState,
                                progressFlow = playerViewModel.progressState,
                                preferences = preferences,
                                isFavorited = activeId in favoriteVideoIds,
                                isSavedToPlaylist = activeId in savedVideoIds,
                                isInPictureInPicture = isInPipMode,
                                onCollapse = { playerViewModel.collapseToMiniPlayer() },
                                onToggleFullscreen = { playerViewModel.toggleFullscreen() },
                                onPlayPause = { playerViewModel.togglePlayPause() },
                                onSeekTo = { playerViewModel.seekTo(it) },
                                onSeekBy = { playerViewModel.seekBy(it) },
                                onPlayPrevious = { playerViewModel.playPreviousInQueue() },
                                onPlayNext = { playerViewModel.playNextInQueue() },
                                onSelectSource = { playerViewModel.selectStreamSource(it) },
                                onSelectSpeed = { playerViewModel.setPlaybackSpeed(it) },
                                onSwitchToMirror = { playerViewModel.switchToEmbedFallback() },
                                onRetry = { playerViewModel.retryActiveVideo() },
                                onSwitchInstanceAndRetry = {
                                    feedViewModel.switchToNextHealthyInstanceAndRetry()
                                    playerViewModel.retryActiveVideo()
                                },
                                onSkipManualSegment = { playerViewModel.skipManualSegment() },
                                onUnskipSegment = { playerViewModel.unskipLastSegment() },
                                onToggleSubscribe = { playerViewModel.toggleSubscriptionForActiveChannel() },
                                onToggleFavorite = { feedViewModel.toggleFavorite(it) },
                                onOpenBookmarkSheet = { bookmarkTargetVideo = it },
                                onOpenCommentsSheet = { feedViewModel.openCommentsSheet(it) },
                                onAddToQueue = { video ->
                                    playerViewModel.addToQueue(video)
                                    scope.launch { snackbarHostState.showSnackbar("Added to playback queue") }
                                },
                                onOpenChannel = { chId ->
                                    playerViewModel.collapseToMiniPlayer()
                                    navController.navigate(ChannelRoute(chId))
                                },
                                onPlayQueueItem = { item ->
                                    playerViewModel.playVideo(item, playerState.queue)
                                },
                                onToggleAudioOnly = { playerViewModel.toggleAudioOnlyMode() },
                                onToggleAmbientMode = { playerViewModel.toggleAmbientMode() },
                                onToggleDanmaku = { playerViewModel.toggleDanmaku() },
                                onToggleLoop = { playerViewModel.toggleLoopCurrent() },
                                onSelectCustomPlayMode = { playerViewModel.setCustomPlayMode(it) },
                                onOpenSleepTimer = { showSleepTimerDialog = true },
                                onOpenDanmakuSettings = { showDanmakuSettingsDialog = true },
                                onOpenQueueSheet = { showQueueSheet = true },
                                onOpenFloatingOverlay = { playerViewModel.openInAppFloatingOverlay() },
                                onSendDanmaku = { playerViewModel.postLocalDanmaku(it) }
                            )
                        }
                    }
                }

                // Modals & Bottom Sheets
                feedState.commentsSheetVideo?.let { video ->
                    CommentsBottomSheet(
                        video = video,
                        comments = feedState.sheetComments,
                        isLoading = feedState.isSheetCommentsLoading,
                        onDismiss = { feedViewModel.closeCommentsSheet() }
                    )
                }

                bookmarkTargetVideo?.let { video ->
                    SaveToPlaylistSheet(
                        video = video,
                        playlists = playlists,
                        onTogglePlaylist = { pid, v -> feedViewModel.toggleVideoInPlaylist(pid, v) },
                        onCreatePlaylist = { name -> feedViewModel.createPlaylist(name) },
                        onDismiss = { bookmarkTargetVideo = null }
                    )
                }

                moreOptionsTargetVideo?.let { video ->
                    val isSub = subscriptions.any { it.channelId == video.channelId }
                    VideoMoreOptionsSheet(
                        video = video,
                        isSubscribed = isSub,
                        onPlayNext = {
                            playerViewModel.insertPlayNext(video)
                            scope.launch { snackbarHostState.showSnackbar("Playing next in queue") }
                        },
                        onAddToQueue = {
                            playerViewModel.addToQueue(video)
                            scope.launch { snackbarHostState.showSnackbar("Added to playback queue") }
                        },
                        onSaveToPlaylist = { bookmarkTargetVideo = video },
                        onOpenChannel = {
                            if (video.channelId.isNotBlank()) {
                                navController.navigate(ChannelRoute(video.channelId))
                            }
                        },
                        onToggleSubscribe = { feedViewModel.toggleSubscriptionForVideo(video) },
                        onDismiss = { moreOptionsTargetVideo = null }
                    )
                }

                if (showQueueSheet) {
                    PlaybackQueueSheet(
                        queue = playerState.queue,
                        activeVideoId = playerState.activeVideo?.videoId,
                        onPlayItem = { item -> playerViewModel.playVideo(item, playerState.queue) },
                        onMoveItem = { from, to -> playerViewModel.moveQueueItem(from, to) },
                        onRemoveItem = { vid -> playerViewModel.removeFromQueue(vid) },
                        onShuffleQueue = { playerViewModel.shuffleQueue() },
                        onClearQueue = { playerViewModel.clearQueue() },
                        onDismiss = { showQueueSheet = false }
                    )
                }

                if (showInstanceSheet) {
                    QuickInstanceSwitcherSheet(
                        instances = instances,
                        activeUrl = preferences.activeInstanceUrl,
                        onSelectInstance = { inst ->
                            feedViewModel.switchInstance(inst)
                            scope.launch { snackbarHostState.showSnackbar("Switched to ${inst.label}") }
                        },
                        onOpenFullSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                        onDismiss = { showInstanceSheet = false }
                    )
                }

                if (showAlertsSheet) {
                    UploadAlertsSheet(
                        alerts = feedState.newUploadsAlertItems,
                        onVideoClick = { video ->
                            playerViewModel.playVideo(video, feedState.newUploadsAlertItems)
                        },
                        onDismiss = { showAlertsSheet = false }
                    )
                }

                if (showMoreMenuSheet) {
                    MoreMenuBottomSheet(
                        hideExplore = preferences.hideExploreTab,
                        hideShorts = preferences.hideShorts,
                        queueCount = playerState.queue.size,
                        onOpenShorts = { navController.navigate(ShortsRoute) { launchSingleTop = true } },
                        onOpenQueue = { showQueueSheet = true },
                        onCreateCustomFeed = { showCreateCustomFeedDialog = true },
                        onCreateGroup = { showCreateGroupDialog = true },
                        onSwitchInstance = { showInstanceSheet = true },
                        onOpenSubscriptions = { navigateTopLevel(SubsRoute) },
                        onOpenLibrary = { navigateTopLevel(LibraryRoute) },
                        onOpenSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                        onDismiss = { showMoreMenuSheet = false }
                    )
                }

                if (showCreateGroupDialog) {
                    CreateFolderGroupDialog(
                        onConfirm = { name ->
                            feedViewModel.createFolderGroup(name)
                            scope.launch { snackbarHostState.showSnackbar("Created folder group \"$name\"") }
                        },
                        onDismiss = { showCreateGroupDialog = false }
                    )
                }

                if (showCreateCustomFeedDialog) {
                    CreateCustomFeedDialog(
                        subscriptions = subscriptions,
                        onConfirm = { name, keywords, ids ->
                            feedViewModel.createCustomFeed(name, keywords, ids)
                            scope.launch { snackbarHostState.showSnackbar("Created custom feed \"$name\"") }
                        },
                        onDismiss = { showCreateCustomFeedDialog = false }
                    )
                }

                if (showSleepTimerDialog) {
                    SleepTimerDialog(
                        remainingSec = playerState.sleepTimerRemainingSec,
                        sleepAtEndOfVideo = playerState.sleepAtEndOfVideo,
                        onSelectMinutes = { mins -> playerViewModel.setSleepTimerMinutes(mins) },
                        onToggleEndOfVideo = { end -> playerViewModel.setSleepAtEndOfVideo(end) },
                        onDismiss = { showSleepTimerDialog = false }
                    )
                }

                if (showDanmakuSettingsDialog) {
                    DanmakuSettingsDialog(
                        enabled = preferences.danmakuEnabled,
                        opacity = preferences.danmakuOpacity,
                        speed = preferences.danmakuSpeed,
                        onToggleEnabled = { playerViewModel.toggleDanmaku() },
                        onOpacityChange = { playerViewModel.setDanmakuOpacity(it) },
                        onSpeedChange = { playerViewModel.setDanmakuSpeed(it) },
                        onDismiss = { showDanmakuSettingsDialog = false }
                    )
                }
            }
        }
    }
}
