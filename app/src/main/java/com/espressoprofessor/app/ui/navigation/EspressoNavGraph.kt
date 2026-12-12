package com.espressoprofessor.app.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.espressoprofessor.app.data.preferences.AppSettings
import com.espressoprofessor.app.di.AppContainer
import com.espressoprofessor.app.di.simpleViewModelFactory
import com.espressoprofessor.app.network.AppReleaseInfo
import com.espressoprofessor.app.network.UpdateCheckResult
import com.espressoprofessor.app.ui.components.FloatingBottomNavBar
import com.espressoprofessor.app.ui.components.FloatingNavItem
import com.espressoprofessor.app.ui.components.UpdateAvailableDialog
import com.espressoprofessor.app.ui.screens.beandetail.BeanDetailScreen
import com.espressoprofessor.app.ui.screens.beandetail.BeanDetailViewModel
import com.espressoprofessor.app.ui.screens.beaneditor.BeanEditorScreen
import com.espressoprofessor.app.ui.screens.beaneditor.BeanEditorViewModel
import com.espressoprofessor.app.ui.screens.hopper.HopperScreen
import com.espressoprofessor.app.ui.screens.hopper.HopperViewModel
import com.espressoprofessor.app.ui.screens.settings.SettingsScreen
import com.espressoprofessor.app.ui.screens.settings.SettingsViewModel
import com.espressoprofessor.app.ui.screens.shotlog.ShotLogScreen
import com.espressoprofessor.app.ui.screens.shotlog.ShotLogViewModel
import com.espressoprofessor.app.ui.screens.vault.VaultScreen
import com.espressoprofessor.app.ui.screens.vault.VaultViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object NavRoutes {
    const val HOPPER = "hopper"
    const val VAULT = "vault"
    const val SETTINGS = "settings"
    const val SHOT_LOG = "shot_log/{beanId}"
    const val BEAN_DETAIL = "bean_detail/{beanId}"
    const val BEAN_EDITOR = "bean_editor?beanId={beanId}"

    fun shotLog(beanId: Long) = "shot_log/$beanId"
    fun beanDetail(beanId: Long) = "bean_detail/$beanId"
    fun beanEditor(beanId: Long? = null): String =
        if (beanId != null && beanId > 0L) "bean_editor?beanId=$beanId" else "bean_editor"
}

private enum class TopLevelTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOPPER(NavRoutes.HOPPER, "Hopper", Icons.Rounded.Coffee),
    VAULT(NavRoutes.VAULT, "Tresor", Icons.Rounded.Inventory2),
    SETTINGS(NavRoutes.SETTINGS, "Einstellungen", Icons.Rounded.Settings)
}

@Composable
fun EspressoNavGraph(
    container: AppContainer
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val scope = rememberCoroutineScope()

    val selectedTab = TopLevelTab.entries.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    val appSettings by container.settingsDataStore.settings.collectAsStateWithLifecycle(
        initialValue = AppSettings()
    )

    var startupAvailableRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }

    LaunchedEffect(Unit) {
        container.appUpdateManager.clearOldDownloadedApks()
        val initialSettings = container.settingsDataStore.settings.first()
        if (initialSettings.autoUpdateCheckEnabled) {
            when (val result = container.appUpdateManager.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    if (result.release.tagName != initialSettings.dismissedUpdateTag) {
                        startupAvailableRelease = result.release
                    }
                }
                UpdateCheckResult.UpToDate,
                is UpdateCheckResult.Error -> Unit
            }
        }
    }

    val navItems = TopLevelTab.entries.map { tab ->
        FloatingNavItem(
            route = tab.route,
            label = tab.label,
            icon = tab.icon
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (selectedTab != null) {
                FloatingBottomNavBar(
                    items = navItems,
                    selectedRoute = selectedTab.route,
                    onSelect = { item ->
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { scaffoldPadding ->
        NavHost(
            navController = navController,
            startDestination = NavRoutes.HOPPER
        ) {
            composable(NavRoutes.HOPPER) {
                val hopperViewModel: HopperViewModel = viewModel(
                    factory = simpleViewModelFactory { HopperViewModel(container.repository) }
                )
                HopperScreen(
                    viewModel = hopperViewModel,
                    imageStorageManager = container.imageStorageManager,
                    defaultInnerBurr = appSettings.defaultInnerBurr,
                    onStartShot = { beanId -> navController.navigate(NavRoutes.shotLog(beanId)) },
                    onOpenBeanDetail = { beanId -> navController.navigate(NavRoutes.beanDetail(beanId)) },
                    onAddBean = { navController.navigate(NavRoutes.beanEditor()) },
                    onOpenVault = {
                        navController.navigate(NavRoutes.VAULT) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    contentPadding = scaffoldPadding
                )
            }

            composable(NavRoutes.VAULT) {
                val vaultViewModel: VaultViewModel = viewModel(
                    factory = simpleViewModelFactory { VaultViewModel(container.repository) }
                )
                VaultScreen(
                    viewModel = vaultViewModel,
                    imageStorageManager = container.imageStorageManager,
                    onOpenBeanDetail = { beanId -> navController.navigate(NavRoutes.beanDetail(beanId)) },
                    onAddBean = { navController.navigate(NavRoutes.beanEditor()) },
                    contentPadding = scaffoldPadding
                )
            }

            composable(NavRoutes.SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = simpleViewModelFactory {
                        SettingsViewModel(
                            settingsDataStore = container.settingsDataStore,
                            backupManager = container.backupManager,
                            appUpdateManager = container.appUpdateManager
                        )
                    }
                )
                SettingsScreen(
                    viewModel = settingsViewModel,
                    appUpdateManager = container.appUpdateManager,
                    contentPadding = scaffoldPadding
                )
            }

            composable(
                route = NavRoutes.SHOT_LOG,
                arguments = listOf(navArgument("beanId") { type = NavType.LongType })
            ) { entry ->
                val beanId = entry.arguments?.getLong("beanId") ?: 0L
                val shotLogViewModel: ShotLogViewModel = viewModel(
                    factory = simpleViewModelFactory {
                        ShotLogViewModel(
                            beanId = beanId,
                            repository = container.repository
                        )
                    }
                )
                ShotLogScreen(
                    viewModel = shotLogViewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = NavRoutes.BEAN_DETAIL,
                arguments = listOf(navArgument("beanId") { type = NavType.LongType })
            ) { entry ->
                val beanId = entry.arguments?.getLong("beanId") ?: 0L
                val detailViewModel: BeanDetailViewModel = viewModel(
                    factory = simpleViewModelFactory {
                        BeanDetailViewModel(
                            beanId = beanId,
                            repository = container.repository
                        )
                    }
                )
                BeanDetailScreen(
                    viewModel = detailViewModel,
                    imageStorageManager = container.imageStorageManager,
                    onBack = { navController.popBackStack() },
                    onEditBean = { id -> navController.navigate(NavRoutes.beanEditor(id)) },
                    onLogShot = { id -> navController.navigate(NavRoutes.shotLog(id)) }
                )
            }

            composable(
                route = NavRoutes.BEAN_EDITOR,
                arguments = listOf(
                    navArgument("beanId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    }
                )
            ) { entry ->
                val rawId = entry.arguments?.getLong("beanId") ?: -1L
                val editBeanId = rawId.takeIf { it > 0L }
                val editorViewModel: BeanEditorViewModel = viewModel(
                    factory = simpleViewModelFactory {
                        BeanEditorViewModel(
                            beanId = editBeanId,
                            repository = container.repository,
                            imageStorageManager = container.imageStorageManager,
                            settingsDataStore = container.settingsDataStore,
                            geminiLabelScanner = container.geminiLabelScanner
                        )
                    }
                )
                BeanEditorScreen(
                    viewModel = editorViewModel,
                    imageStorageManager = container.imageStorageManager,
                    onBack = { navController.popBackStack() },
                    onSaved = { _ -> navController.popBackStack() }
                )
            }
        }
    }

    startupAvailableRelease?.let { release ->
        UpdateAvailableDialog(
            release = release,
            appUpdateManager = container.appUpdateManager,
            showSkipButton = true,
            onDismiss = { startupAvailableRelease = null },
            onSkipVersion = { tag ->
                startupAvailableRelease = null
                scope.launch {
                    container.settingsDataStore.setDismissedUpdateTag(tag)
                }
            }
        )
    }
}
