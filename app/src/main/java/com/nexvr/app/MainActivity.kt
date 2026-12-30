package com.nexvr.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nexvr.app.ui.MainViewModel
import com.nexvr.app.ui.screens.HomeScreen
import com.nexvr.app.ui.screens.LibraryScreen
import com.nexvr.app.ui.screens.NexVrSplashOverlay
import com.nexvr.app.ui.screens.SettingsScreen
import com.nexvr.app.ui.screens.VrExperienceScreen
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexVrTheme

private enum class NexRoute(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    LIBRARY("library", "Library", Icons.Rounded.VideoLibrary),
    VR_HUB("vr_hub", "VR Hub", Icons.Rounded.ViewInAr),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            NexVrTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                val context = LocalContext.current
                var showSplash by remember { mutableStateOf(true) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    viewModel.onPermissionResult(granted)
                }

                val importLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.importVideoUri(
                            uri = uri,
                            launchAfterImport = true,
                            context = context
                        )
                    }
                }

                val navigateToTab: (String) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = NexBlack,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            val navBackStackEntry by navController.currentBackStackEntryAsState()
                            val currentDestination = navBackStackEntry?.destination
                            NavigationBar(
                                containerColor = NexSurface,
                                tonalElevation = 0.dp
                            ) {
                                NexRoute.entries.forEach { tab ->
                                    val selected = currentDestination?.hierarchy?.any {
                                        it.route == tab.route
                                    } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NexCyan,
                                            selectedTextColor = NexCyan,
                                            indicatorColor = NexSurfaceElevated,
                                            unselectedIconColor = NexTextMuted,
                                            unselectedTextColor = NexTextMuted
                                        )
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = NexRoute.HOME.route,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(NexRoute.HOME.route) {
                                HomeScreen(
                                    state = state,
                                    thumbnailCache = viewModel.thumbnailCache,
                                    onPlayVideo = { video, proj, stereo ->
                                        viewModel.launchPlayer(context, video, proj, stereo)
                                    },
                                    onImportAndPlay = {
                                        importLauncher.launch(arrayOf("video/*"))
                                    },
                                    onRequestMediaPermission = {
                                        permissionLauncher.launch(viewModel.requiredMediaPermission())
                                    },
                                    onNavigateLibrary = { navigateToTab(NexRoute.LIBRARY.route) },
                                    onNavigateVrHub = { navigateToTab(NexRoute.VR_HUB.route) },
                                    onNavigateSettings = { navigateToTab(NexRoute.SETTINGS.route) }
                                )
                            }

                            composable(NexRoute.LIBRARY.route) {
                                LibraryScreen(
                                    state = state,
                                    thumbnailCache = viewModel.thumbnailCache,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onFilterSelect = viewModel::selectFilter,
                                    onRefresh = viewModel::refreshLibrary,
                                    onImportVideo = {
                                        importLauncher.launch(arrayOf("video/*"))
                                    },
                                    onRequestPermission = {
                                        permissionLauncher.launch(viewModel.requiredMediaPermission())
                                    },
                                    onPlayVideo = { video ->
                                        viewModel.launchPlayer(context, video)
                                    }
                                )
                            }

                            composable(NexRoute.VR_HUB.route) {
                                VrExperienceScreen(
                                    state = state,
                                    onSetVrMode = viewModel::setVrModeEnabled,
                                    onSetIpd = viewModel::setIpdMm,
                                    onSetFov = viewModel::setFovDegrees,
                                    onSetDistortion = viewModel::setBarrelDistortionEnabled,
                                    onLaunchVideo = { video, proj, stereo ->
                                        viewModel.launchPlayer(
                                            context = context,
                                            video = video,
                                            overrideProjection = proj,
                                            overrideStereo = stereo,
                                            forceVrMode = true
                                        )
                                    },
                                    onImportAndPlay = {
                                        importLauncher.launch(arrayOf("video/*"))
                                    }
                                )
                            }

                            composable(NexRoute.SETTINGS.route) {
                                SettingsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                        }
                    }

                    NexVrSplashOverlay(
                        visible = showSplash,
                        onSplashFinished = { showSplash = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshLibrary()
    }
}
