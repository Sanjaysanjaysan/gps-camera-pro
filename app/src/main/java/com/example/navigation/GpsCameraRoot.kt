package com.example.navigation

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionSetupScreen
import com.example.ui.screens.PhotoDetailScreen
import com.example.ui.screens.PhotoPreviewScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StampCustomizationScreen
import com.example.util.ShareUtils
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.UiEvent

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_LEVEL_DESTINATIONS = listOf(
    TopLevelDestination(
        route = AppRoutes.ROUTE_CAMERA,
        label = "Camera",
        selectedIcon = Icons.Filled.CameraAlt,
        unselectedIcon = Icons.Outlined.CameraAlt,
        testTag = "nav_tab_camera"
    ),
    TopLevelDestination(
        route = AppRoutes.ROUTE_GALLERY,
        label = "Gallery",
        selectedIcon = Icons.Filled.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
        testTag = "nav_tab_gallery"
    ),
    TopLevelDestination(
        route = AppRoutes.ROUTE_PROJECTS,
        label = "Projects",
        selectedIcon = Icons.Filled.FolderCopy,
        unselectedIcon = Icons.Outlined.FolderCopy,
        testTag = "nav_tab_projects"
    ),
    TopLevelDestination(
        route = AppRoutes.ROUTE_SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

@Composable
fun GpsCameraRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in TOP_LEVEL_DESTINATIONS.map { it.route }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message, duration = SnackbarDuration.Short)
                }
                is UiEvent.PhotoCaptured -> {
                    navController.navigate(AppRoutes.photoPreview(event.photoId))
                }
                is UiEvent.PdfReady -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "A4 PDF report ready (${event.photoCount} photo${if (event.photoCount == 1) "" else "s"})",
                        actionLabel = "Share PDF",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        ShareUtils.sharePdfFile(context, event.file)
                    }
                }
            }
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp && showTopLevelNav

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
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
                if (useNavigationRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TOP_LEVEL_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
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
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.ROUTE_SPLASH
                    ) {
                        composable(AppRoutes.ROUTE_SPLASH) {
                            SplashScreen(
                                onFinished = {
                                    val hasCamera = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val nextRoute = when {
                                        !settings.onboardingCompleted -> AppRoutes.ROUTE_ONBOARDING
                                        !hasCamera -> AppRoutes.ROUTE_PERMISSIONS
                                        else -> AppRoutes.ROUTE_CAMERA
                                    }
                                    navController.navigate(nextRoute) {
                                        popUpTo(AppRoutes.ROUTE_SPLASH) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.ROUTE_ONBOARDING) {
                            OnboardingScreen(
                                onComplete = {
                                    viewModel.completeOnboarding()
                                    val hasCamera = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val next = if (hasCamera) AppRoutes.ROUTE_CAMERA else AppRoutes.ROUTE_PERMISSIONS
                                    navController.navigate(next) {
                                        popUpTo(AppRoutes.ROUTE_ONBOARDING) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.ROUTE_PERMISSIONS) {
                            PermissionSetupScreen(
                                onContinueToCamera = {
                                    navController.navigate(AppRoutes.ROUTE_CAMERA) {
                                        popUpTo(AppRoutes.ROUTE_PERMISSIONS) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(AppRoutes.ROUTE_CAMERA) {
                            CameraScreen(
                                viewModel = viewModel,
                                onOpenGallery = { navigateTopLevel(AppRoutes.ROUTE_GALLERY) },
                                onOpenStampCustomization = {
                                    navController.navigate(AppRoutes.ROUTE_STAMP_CUSTOMIZATION)
                                },
                                onOpenPhotoDetail = { photoId ->
                                    navController.navigate(AppRoutes.photoDetail(photoId))
                                }
                            )
                        }

                        composable(AppRoutes.ROUTE_GALLERY) {
                            GalleryScreen(
                                viewModel = viewModel,
                                onOpenPhotoDetail = { photoId ->
                                    navController.navigate(AppRoutes.photoDetail(photoId))
                                },
                                onNavigateToCamera = { navigateTopLevel(AppRoutes.ROUTE_CAMERA) }
                            )
                        }

                        composable(AppRoutes.ROUTE_PROJECTS) {
                            ProjectsScreen(
                                viewModel = viewModel,
                                onOpenProjectInGallery = { projectId ->
                                    viewModel.updateGalleryFilter { it.copy(projectIdFilter = projectId) }
                                    navigateTopLevel(AppRoutes.ROUTE_GALLERY)
                                }
                            )
                        }

                        composable(AppRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onOpenStampCustomization = {
                                    navController.navigate(AppRoutes.ROUTE_STAMP_CUSTOMIZATION)
                                },
                                onOpenPrivacyPolicy = {
                                    navController.navigate(AppRoutes.ROUTE_PRIVACY_POLICY)
                                },
                                onOpenAbout = {
                                    navController.navigate(AppRoutes.ROUTE_ABOUT)
                                }
                            )
                        }

                        composable(
                            route = AppRoutes.ROUTE_PHOTO_PREVIEW,
                            arguments = listOf(navArgument("photoId") { type = NavType.LongType })
                        ) { entry ->
                            val photoId = entry.arguments?.getLong("photoId") ?: return@composable
                            PhotoPreviewScreen(
                                photoId = photoId,
                                viewModel = viewModel,
                                onBackToCamera = { navController.popBackStack() },
                                onOpenDetails = { id ->
                                    navController.navigate(AppRoutes.photoDetail(id)) {
                                        popUpTo(AppRoutes.ROUTE_CAMERA)
                                    }
                                }
                            )
                        }

                        composable(
                            route = AppRoutes.ROUTE_PHOTO_DETAIL,
                            arguments = listOf(navArgument("photoId") { type = NavType.LongType })
                        ) { entry ->
                            val photoId = entry.arguments?.getLong("photoId") ?: return@composable
                            PhotoDetailScreen(
                                photoId = photoId,
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.ROUTE_STAMP_CUSTOMIZATION) {
                            StampCustomizationScreen(
                                viewModel = viewModel,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.ROUTE_PRIVACY_POLICY) {
                            PrivacyPolicyScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        composable(AppRoutes.ROUTE_ABOUT) {
                            AboutScreen(
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
