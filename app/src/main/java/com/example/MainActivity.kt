package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.di.AppContainer
import com.example.ui.screens.CameraStudioScreen
import com.example.ui.screens.DraftPreviewScreen
import com.example.ui.screens.ScriptEditorScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.screens.VideoDetailScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.FocoScriptTheme
import com.example.ui.theme.StudioObsidian
import com.example.ui.viewmodel.StudioEvent
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.flow.collectLatest

private object Routes {
    const val STUDIO = "studio"
    const val SCRIPTS = "scripts"
    const val VIDEOS = "videos"
    const val PREVIEW = "preview"
    const val VIDEO_DETAIL = "video_detail/{videoId}"
    const val SCRIPT_EDITOR = "script_editor/{scriptId}"

    fun videoDetail(videoId: Long) = "video_detail/$videoId"
    fun scriptEditor(scriptId: Long?) = "script_editor/${scriptId ?: -1L}"
}

private data class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topTabs = listOf(
    TopTab(
        route = Routes.STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Filled.Videocam,
        unselectedIcon = Icons.Outlined.Videocam,
        testTag = "nav_tab_studio"
    ),
    TopTab(
        route = Routes.SCRIPTS,
        labelRes = R.string.nav_scripts,
        selectedIcon = Icons.Filled.Description,
        unselectedIcon = Icons.Outlined.Description,
        testTag = "nav_tab_scripts"
    ),
    TopTab(
        route = Routes.VIDEOS,
        labelRes = R.string.nav_videos,
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_tab_videos"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        val container = AppContainer(applicationContext)

        setContent {
            FocoScriptTheme {
                val studioViewModel: StudioViewModel = viewModel(
                    factory = StudioViewModel.Factory(application, container)
                )
                FocoScriptApp(
                    viewModel = studioViewModel,
                    onKeepScreenOn = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FocoScriptApp(
    viewModel: StudioViewModel,
    onKeepScreenOn: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var isRecordingActive by remember { mutableStateOf(false) }
    val pendingDraft by viewModel.pendingDraft.collectAsStateWithLifecycle()

    val isTopLevelRoute = currentRoute == Routes.STUDIO ||
        currentRoute == Routes.SCRIPTS ||
        currentRoute == Routes.VIDEOS
    val showBottomBar = isTopLevelRoute && !isRecordingActive

    // Keep screen awake whenever user is on Studio camera viewfinder
    LaunchedEffect(currentRoute) {
        onKeepScreenOn(currentRoute == Routes.STUDIO || currentRoute == Routes.PREVIEW)
    }

    // Handle one-shot navigation and feedback events
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is StudioEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is StudioEvent.OpenDraftPreview -> {
                    navController.navigate(Routes.PREVIEW) {
                        launchSingleTop = true
                    }
                }
                is StudioEvent.SavedToGallery -> {
                    navController.navigate(Routes.VIDEOS) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = false
                        }
                        launchSingleTop = true
                    }
                }
                is StudioEvent.DraftDiscarded -> {
                    if (navController.currentDestination?.route == Routes.PREVIEW) {
                        navController.popBackStack()
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            )
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    topTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = if (tab.route == Routes.STUDIO) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                selectedTextColor = if (tab.route == Routes.STUDIO) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                indicatorColor = if (tab.route == Routes.STUDIO) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.STUDIO
            ) {
                composable(Routes.STUDIO) {
                    CameraStudioScreen(
                        viewModel = viewModel,
                        isRecordingActive = isRecordingActive,
                        onRecordingStateChanged = { recording -> isRecordingActive = recording },
                        onEditScript = { id ->
                            navController.navigate(Routes.scriptEditor(id))
                        }
                    )
                }

                composable(Routes.SCRIPTS) {
                    ScriptsScreen(
                        viewModel = viewModel,
                        onCreateOrEditScript = { id ->
                            navController.navigate(Routes.scriptEditor(id))
                        },
                        onLoadInStudio = { scriptId ->
                            viewModel.setActiveScript(scriptId)
                            navController.navigate(Routes.STUDIO) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }

                composable(Routes.VIDEOS) {
                    VideosScreen(
                        viewModel = viewModel,
                        onOpenVideo = { videoId ->
                            navController.navigate(Routes.videoDetail(videoId))
                        },
                        onGoToStudio = {
                            navController.navigate(Routes.STUDIO) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }

                composable(Routes.PREVIEW) {
                    val draft = pendingDraft
                    if (draft != null) {
                        DraftPreviewScreen(
                            draft = draft,
                            viewModel = viewModel,
                            onDoneBackToStudio = {
                                navController.popBackStack(Routes.STUDIO, inclusive = false)
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            navController.popBackStack(Routes.STUDIO, inclusive = false)
                        }
                    }
                }

                composable(
                    route = Routes.VIDEO_DETAIL,
                    arguments = listOf(navArgument("videoId") { type = NavType.LongType })
                ) { entry ->
                    val videoId = entry.arguments?.getLong("videoId") ?: -1L
                    VideoDetailScreen(
                        videoId = videoId,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.SCRIPT_EDITOR,
                    arguments = listOf(navArgument("scriptId") { type = NavType.LongType })
                ) { entry ->
                    val rawId = entry.arguments?.getLong("scriptId") ?: -1L
                    ScriptEditorScreen(
                        scriptId = rawId.takeIf { it > 0L },
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                        onSavedAndOpenStudio = {
                            navController.navigate(Routes.STUDIO) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = false
                                }
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }
        }
    }
}
