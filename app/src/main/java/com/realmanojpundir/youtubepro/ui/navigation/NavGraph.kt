/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.ui.navigation

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.Composable
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.realmanojpundir.youtubepro.MainViewModel
import com.realmanojpundir.youtubepro.ui.screens.home.HomeScreen
import com.realmanojpundir.youtubepro.ui.screens.home.HomeViewModel
import com.realmanojpundir.youtubepro.ui.screens.onboarding.InterestsSelectionScreen
import com.realmanojpundir.youtubepro.ui.screens.onboarding.OnboardingViewModel
import com.realmanojpundir.youtubepro.ui.screens.library.LibraryScreen
import com.realmanojpundir.youtubepro.ui.screens.library.LibraryViewModel
import com.realmanojpundir.youtubepro.ui.screens.channel.ChannelScreen
import com.realmanojpundir.youtubepro.ui.screens.channel.ChannelViewModel
import com.realmanojpundir.youtubepro.ui.screens.history.HistoryScreen
import com.realmanojpundir.youtubepro.ui.screens.player.PlayerScreen
import com.realmanojpundir.youtubepro.ui.screens.player.PlayerViewModel
import com.realmanojpundir.youtubepro.ui.screens.playlist.PlaylistScreen
import com.realmanojpundir.youtubepro.ui.screens.playlist.PlaylistViewModel
import com.realmanojpundir.youtubepro.ui.screens.playlist.PlaylistUiState
import com.realmanojpundir.youtubepro.ui.screens.search.SearchScreen
import com.realmanojpundir.youtubepro.ui.screens.search.SearchViewModel
import com.realmanojpundir.youtubepro.ui.screens.settings.SettingsScreen
import com.realmanojpundir.youtubepro.ui.screens.settings.SettingsViewModel
import com.realmanojpundir.youtubepro.ui.screens.settings.UpdateViewModel
import com.realmanojpundir.youtubepro.ui.screens.settings.DataManagementScreen
import com.realmanojpundir.youtubepro.ui.screens.settings.DataManagementViewModel
import com.realmanojpundir.youtubepro.ui.screens.settings.AppearanceCustomizationScreen
import com.realmanojpundir.youtubepro.ui.screens.settings.RecommendationSettingsScreen
import com.realmanojpundir.youtubepro.ui.screens.subscriptions.SubscriptionsScreen
import com.realmanojpundir.youtubepro.ui.screens.subscriptions.SubscriptionFeedScreen
import com.realmanojpundir.youtubepro.ui.screens.subscriptions.SubscriptionsFeedViewModel
import com.realmanojpundir.youtubepro.ui.screens.dj.YouTubeDjScreen

import androidx.navigation.toRoute

@OptIn(UnstableApi::class)
@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: Destination = Destination.Home,
    onBarsVisibilityChange: (Boolean) -> Unit
) {
    val activity = LocalActivity.current as ComponentActivity
    val playerViewModel: PlayerViewModel = hiltViewModel(activity)
    val libraryViewModel: LibraryViewModel = hiltViewModel(activity)
    val mainViewModel: MainViewModel = hiltViewModel(activity)

    val springSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    
    val slideSpring = spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    androidx.compose.runtime.LaunchedEffect(navController) {
        navController.currentBackStackEntryFlow.collect {
            onBarsVisibilityChange(true)
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            val initial = initialState.destination.route?.toDestination()
            val target = targetState.destination.route?.toDestination()
            val isBottomTab = initial?.isTopLevel == true && target?.isTopLevel == true
            
            if (isBottomTab) {
                fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing))
            } else {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = slideSpring
                ) + fadeIn(animationSpec = tween(200))
            }
        },
        exitTransition = {
            val initial = initialState.destination.route?.toDestination()
            val target = targetState.destination.route?.toDestination()
            val isBottomTab = initial?.isTopLevel == true && target?.isTopLevel == true
            
            if (isBottomTab) {
                fadeOut(animationSpec = tween(200, easing = FastOutSlowInEasing))
            } else {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Start,
                    animationSpec = slideSpring
                ) + fadeOut(animationSpec = tween(200))
            }
        },
        popEnterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = slideSpring
            ) + fadeIn(animationSpec = tween(300))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = slideSpring
            ) + fadeOut(animationSpec = tween(300))
        }
    ) {
        composable<Destination.Home> {
            val viewModel: HomeViewModel = hiltViewModel()
            HomeScreen(
                viewModel = viewModel,
                libraryViewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onChannelClick = { channelUrl: String ->
                    navController.navigate(Destination.Channel(channelUrl))
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                },
                onNavigateToDownloads = {
                    navController.navigate(Destination.Downloads) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable<Destination.Subscriptions> {
            val viewModel: SubscriptionsFeedViewModel = hiltViewModel()
            SubscriptionFeedScreen(
                viewModel = viewModel,
                libraryViewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onChannelClick = { channelUrl: String ->
                    navController.navigate(Destination.Channel(channelUrl))
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                },
                onNavigateToDownloads = {
                    navController.navigate(Destination.Downloads) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSubscriptionsList = {
                    navController.navigate(Destination.SubscriptionsList) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable<Destination.SubscriptionsList> {
            SubscriptionsScreen(
                viewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onBackClick = { navController.popBackStack() },
                onChannelClick = { channelUrl ->
                    navController.navigate(Destination.Channel(channelUrl))
                },
                showTopAppBar = true
            )
        }
        composable<Destination.Library> {
            LibraryScreen(
                viewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                },
                onChannelClick = { channelUrl ->
                    navController.navigate(Destination.Channel(channelUrl))
                },
                onPlaylistClick = { playlistId ->
                    navController.navigate(Destination.Playlist(playlistId))
                },
                onSeeAllHistory = { navController.navigate(Destination.History) { launchSingleTop = true } },
                onSeeAllSubscriptions = { navController.navigate(Destination.SubscriptionsList) { launchSingleTop = true } },
                onSeeAllDownloads = { navController.navigate(Destination.Downloads) { launchSingleTop = true } }
            )
        }
        composable<Destination.Downloads> {
            com.realmanojpundir.youtubepro.ui.screens.library.DownloadsScreen(
                viewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onBack = { navController.popBackStack() },
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                }
            )
        }
        composable<Destination.Settings> {
            val viewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = viewModel,
                onViewHistory = { navController.navigate(Destination.History) { launchSingleTop = true } },
                onDataManagement = { navController.navigate(Destination.DataManagement) },
                onAppearanceCustomization = { navController.navigate(Destination.AppearanceCustomization) },
                onRecommendationSettings = { navController.navigate(Destination.RecommendationSettings) },
                onBack = { navController.popBackStack() }
            )
        }
        composable<Destination.AppearanceCustomization> {
            val viewModel: SettingsViewModel = hiltViewModel()
            AppearanceCustomizationScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable<Destination.RecommendationSettings> {
            val viewModel: SettingsViewModel = hiltViewModel()
            RecommendationSettingsScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable<Destination.DataManagement> {
            val viewModel: DataManagementViewModel = hiltViewModel()
            DataManagementScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable<Destination.YouTubeDj> {
            androidx.compose.runtime.LaunchedEffect(Unit) {
                playerViewModel.stopPlayback()
            }
            YouTubeDjScreen(
                onBackClick = { navController.popBackStack() }
            )
        }
        composable<Destination.History> {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            HistoryScreen(
                settingsViewModel = settingsViewModel,
                historyViewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onBack = { navController.popBackStack() },
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                },
                onDiscoverVideos = {
                    navController.navigate(Destination.Home) {
                        popUpTo(Destination.Home) { inclusive = true }
                    }
                }
            )
        }
        composable<Destination.Channel> { backStackEntry ->
            val channel: Destination.Channel = backStackEntry.toRoute()
            val viewModel: ChannelViewModel = hiltViewModel()
            ChannelScreen(
                channelUrl = channel.channelUrl,
                viewModel = viewModel,
                libraryViewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onNavigateToDownloads = {
                    navController.navigate(Destination.Downloads) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() },
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                },
                onPlaylistClick = { playlistId ->
                    navController.navigate(Destination.Playlist(playlistId))
                }
            )
        }
        composable<Destination.Playlist> { backStackEntry ->
            val playlist: Destination.Playlist = backStackEntry.toRoute()
            val viewModel: PlaylistViewModel = hiltViewModel()
            PlaylistScreen(
                playlistId = playlist.playlistId,
                viewModel = viewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onNavigateToDownloads = {
                    navController.navigate(Destination.Downloads) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() },
                onVideoClick = { video ->
                    playerViewModel.loadVideo(
                        video = video,
                        playlistId = playlist.playlistId,
                        playlistTitle = (viewModel.uiState.value as? PlaylistUiState.Success)?.details?.title
                    )
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                }
            )
        }
        composable<Destination.Search> { backStackEntry ->
            val search: Destination.Search = backStackEntry.toRoute()
            val viewModel: SearchViewModel = hiltViewModel()
            val mainViewModel: MainViewModel = hiltViewModel(activity)
            val updateViewModel: UpdateViewModel = hiltViewModel(activity)

            androidx.compose.runtime.LaunchedEffect(search.query) {
                if (!search.query.isNullOrBlank()) {
                    viewModel.onQueryChange(search.query)
                    viewModel.search(search.query)
                }
            }

            SearchScreen(
                viewModel = viewModel,
                mainViewModel = mainViewModel,
                updateViewModel = updateViewModel,
                libraryViewModel = libraryViewModel,
                onBarsVisibilityChange = onBarsVisibilityChange,
                onVideoClick = { video ->
                    playerViewModel.loadVideo(video)
                },
                onAddToPlaylistClick = { video ->
                    mainViewModel.showPlaylistSelection(video)
                },
                onChannelClick = { channelUrl ->
                    navController.navigate(Destination.Channel(channelUrl))
                },
                onPlaylistClick = { playlistId ->
                    navController.navigate(Destination.Playlist(playlistId))
                },
                onNavigateToDownloads = {
                    navController.navigate(Destination.Downloads) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(Destination.Settings) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable<Destination.Onboarding> {
            val viewModel: OnboardingViewModel = hiltViewModel()
            InterestsSelectionScreen(
                viewModel = viewModel,
                onComplete = {
                    navController.navigate(Destination.Home) {
                        popUpTo(Destination.Onboarding) { inclusive = true }
                    }
                }
            )
        }
    }
}
