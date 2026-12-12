package com.espressoprofessor.app.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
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
import com.espressoprofessor.app.di.AppContainer
import com.espressoprofessor.app.di.simpleViewModelFactory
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

    val showBottomBar = TopLevelTab.entries.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    val appSettings by container.settingsDataStore.settings.collectAsStateWithLifecycle(
        initialValue = com.espressoprofessor.app.data.preferences.AppSettings()
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp
                ) {
                    TopLevelTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == tab.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(imageVector = tab.icon, contentDescription = tab.label)
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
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
                            backupManager = container.backupManager
                        )
                    }
                )
                SettingsScreen(
                    viewModel = settingsViewModel,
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
}
