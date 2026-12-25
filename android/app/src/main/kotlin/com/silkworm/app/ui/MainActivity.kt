package com.silkworm.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.AppBlocking
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.silkworm.app.ui.screens.HomeScreen
import com.silkworm.app.ui.screens.RulesScreen
import com.silkworm.app.ui.screens.WhitelistScreen
import com.silkworm.app.ui.theme.SilkwormTheme
import com.silkworm.app.util.SystemSettingsNavigator

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SilkwormTheme {
                SilkwormRootScaffold(
                    viewModel = viewModel,
                    onOpenAccessibility = { SystemSettingsNavigator.openAccessibilitySettings(this) },
                    onOpenAppDetails = { SystemSettingsNavigator.openAppDetailsSettings(this) },
                    onRequestBatteryWhitelist = { SystemSettingsNavigator.requestIgnoreBatteryOptimizations(this) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SilkwormRootScaffold(
    viewModel: MainViewModel,
    onOpenAccessibility: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onRequestBatteryWhitelist: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val serviceConnected by viewModel.serviceConnected.collectAsStateWithLifecycle()
    val logs by viewModel.skipLogs.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val appsLoading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val importing by viewModel.importingSubscription.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        if (!banner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(banner!!)
            viewModel.consumeStatusBanner()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Silkworm"
                            1 -> "规则与订阅"
                            else -> "应用白名单"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    label = { Text("总览") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Outlined.Rule, contentDescription = null) },
                    label = { Text("规则") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Outlined.AppBlocking, contentDescription = null) },
                    label = { Text("白名单") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeScreen(
                    settings = settings,
                    permissions = permissions,
                    serviceConnected = serviceConnected,
                    logs = logs,
                    onToggleMaster = viewModel::setMasterEnabled,
                    onOpenAccessibility = onOpenAccessibility,
                    onOpenAppDetails = onOpenAppDetails,
                    onRequestBatteryWhitelist = onRequestBatteryWhitelist,
                    onClearLogs = viewModel::clearSkipLogs,
                    onResetStats = viewModel::resetSkipStats
                )

                1 -> RulesScreen(
                    settings = settings,
                    importing = importing,
                    onToggleHeuristic = viewModel::setHeuristicEnabled,
                    onToggleShowToast = viewModel::setShowSkipToast,
                    onChangeSplashWindowMs = viewModel::setSplashWindowMs,
                    onImportUrl = viewModel::importSubscriptionFromUrl,
                    onImportJson = viewModel::importSubscriptionFromJson,
                    onRemoveSubscription = viewModel::removeSubscription
                )

                else -> WhitelistScreen(
                    apps = installedApps,
                    whitelistedPackages = settings.whitelistedPackages,
                    loading = appsLoading,
                    onToggleWhitelist = viewModel::toggleWhitelist
                )
            }
        }
    }
}
