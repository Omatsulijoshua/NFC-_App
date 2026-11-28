package com.nfcbusinspector.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nfcbusinspector.features.carddetails.CardDetailsScreen
import com.nfcbusinspector.features.carddetails.CardDetailsViewModel
import com.nfcbusinspector.features.history.HistoryScreen
import com.nfcbusinspector.features.history.HistoryViewModel
import com.nfcbusinspector.features.home.HomeScreen
import com.nfcbusinspector.features.home.HomeViewModel
import com.nfcbusinspector.features.scan.ScanScreen
import com.nfcbusinspector.features.scan.ScanViewModel
import com.nfcbusinspector.features.settings.SettingsScreen
import com.nfcbusinspector.features.settings.SettingsViewModel
import com.nfcbusinspector.features.testtaglab.TestTagLabScreen
import com.nfcbusinspector.features.testtaglab.TestTagLabViewModel
import com.nfcbusinspector.ui.util.NfcSettingsLauncher

object NavRoutes {
    const val HOME = "home"
    const val SCAN = "scan"
    const val CARD_DETAILS = "card_details/{scanId}"
    const val HISTORY = "history"
    const val TEST_TAG_LAB = "test_tag_lab"
    const val SETTINGS = "settings"

    fun cardDetailsRoute(scanId: String): String = "card_details/$scanId"
}

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val topLevelDestinations = listOf(
    TopLevelDestination(NavRoutes.HOME, "Inspect", Icons.Default.Home, "nav_home"),
    TopLevelDestination(NavRoutes.HISTORY, "History", Icons.Default.History, "nav_history"),
    TopLevelDestination(NavRoutes.TEST_TAG_LAB, "Test Lab", Icons.Default.Science, "nav_test_tag_lab"),
    TopLevelDestination(NavRoutes.SETTINGS, "Settings", Icons.Default.Settings, "nav_settings")
)

@Composable
fun NfcBusInspectorAppShell(
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val showBottomBar = currentRoute in topLevelDestinations.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    topLevelDestinations.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = destination.label
                                )
                            },
                            label = { Text(destination.label) },
                            modifier = Modifier.testTag(destination.testTag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = NavRoutes.HOME,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(NavRoutes.HOME) {
                val viewModel: HomeViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(
                    uiState = uiState,
                    onStartScanClick = { navController.navigate(NavRoutes.SCAN) },
                    onScanItemClick = { scanId ->
                        navController.navigate(NavRoutes.cardDetailsRoute(scanId))
                    },
                    onViewAllHistoryClick = {
                        navController.navigate(NavRoutes.HISTORY) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onRefreshAvailability = viewModel::refreshNfcAvailability,
                    onOpenNfcSettingsClick = { NfcSettingsLauncher.openNfcSettings(context) }
                )
            }

            composable(NavRoutes.SCAN) {
                val viewModel: ScanViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                ScanScreen(
                    uiState = uiState,
                    onCancelClick = { navController.popBackStack() },
                    onScanCompleted = { scanId ->
                        navController.navigate(NavRoutes.cardDetailsRoute(scanId)) {
                            popUpTo(NavRoutes.SCAN) { inclusive = true }
                        }
                    },
                    onRecordDemoScan = viewModel::recordDiagnosticDemoScan,
                    onSimulateError = {
                        viewModel.reportScanError("TagLostException: Card removed from NFC RF field during read.")
                    },
                    onRetryScan = viewModel::resetToWaiting,
                    onScreenResumed = viewModel::onScreenResumed,
                    onScreenPausedOrDisposed = viewModel::onScreenPausedOrDisposed,
                    onOpenNfcSettingsClick = { NfcSettingsLauncher.openNfcSettings(context) }
                )
            }

            composable(
                route = NavRoutes.CARD_DETAILS,
                arguments = listOf(navArgument("scanId") { type = NavType.StringType })
            ) {
                val viewModel: CardDetailsViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                CardDetailsScreen(
                    uiState = uiState,
                    onBackClick = { navController.popBackStack() },
                    onToggleIncludeRawUidForTestTag = viewModel::setIncludeRawUidForOwnedTestTag,
                    onExportFeedback = viewModel::notifyExportFeedback
                )
            }

            composable(NavRoutes.HISTORY) {
                val viewModel: HistoryViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HistoryScreen(
                    uiState = uiState,
                    onScanItemClick = { scanId ->
                        navController.navigate(NavRoutes.cardDetailsRoute(scanId))
                    },
                    onDeleteScan = viewModel::deleteScan,
                    onClearAllHistory = viewModel::clearAllHistory
                )
            }

            composable(NavRoutes.TEST_TAG_LAB) {
                val viewModel: TestTagLabViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                TestTagLabScreen(
                    uiState = uiState,
                    onSelectMode = viewModel::selectMode,
                    onSelectRecordType = viewModel::updateRecordType,
                    onUpdateContent = viewModel::updateRecordContent,
                    onToggleAuthorizationConfirmation = viewModel::setUserConfirmedAuthorizedTestTag,
                    onArmWriteClick = viewModel::armWriteOperation,
                    onCancelArmedWriteClick = viewModel::cancelArmedWrite,
                    onSimulateTestTagWriteAndVerify = viewModel::simulateAuthorizedTestTagWriteAndVerify,
                    onSimulateTransitCardBlocked = viewModel::simulateTransitCardBlockedInLab,
                    onScreenResumed = viewModel::onScreenResumed,
                    onScreenPausedOrDisposed = viewModel::onScreenPausedOrDisposed
                )
            }

            composable(NavRoutes.SETTINGS) {
                val viewModel: SettingsViewModel = hiltViewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = uiState,
                    onToggleRawUidStorage = viewModel::setAllowRawTestTagUidStorage,
                    onClearAllLocalData = viewModel::clearAllLocalData
                )
            }
        }
    }
}
