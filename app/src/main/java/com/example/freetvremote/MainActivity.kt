package com.example.freetvremote

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.core.content.FileProvider
import com.example.freetvremote.model.AppLanguage
import com.example.freetvremote.model.ThemePreference
import com.example.freetvremote.ui.RemoteViewModel
import com.example.freetvremote.ui.AppUpdateViewModel
import com.example.freetvremote.ui.screens.AppsScreen
import com.example.freetvremote.ui.screens.DevicesScreen
import com.example.freetvremote.ui.screens.RemoteScreen
import com.example.freetvremote.ui.screens.SettingsScreen
import com.example.freetvremote.ui.theme.FreetvremoteTheme
import java.io.File

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val remoteViewModel: RemoteViewModel = viewModel()
            val appUpdateViewModel: AppUpdateViewModel = viewModel()
            val themePreference by remoteViewModel.themePreference.collectAsState()
            val darkTheme = when (themePreference) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            FreetvremoteTheme(themePreference = themePreference) {
                FreetvremoteApp(
                    viewModel = remoteViewModel,
                    appUpdateViewModel = appUpdateViewModel,
                    appLanguage = AppLanguage.fromLanguageTags(
                        AppCompatDelegate.getApplicationLocales().toLanguageTags()
                    ),
                    onAppLanguageChange = { language ->
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(language.languageTag)
                        )
                    }
                )
            }
        }
    }
}

enum class AppDestinations(
    val labelRes: Int,
    val icon: ImageVector
) {
    REMOTE(com.example.freetvremote.R.string.nav_remote, Icons.Rounded.SettingsRemote),
    APPS(com.example.freetvremote.R.string.nav_apps, Icons.Rounded.Apps),
    DEVICES(com.example.freetvremote.R.string.nav_devices, Icons.Rounded.Tv),
    SETTINGS(com.example.freetvremote.R.string.nav_settings, Icons.Rounded.Settings)
}

@Composable
fun FreetvremoteApp(
    viewModel: RemoteViewModel,
    appUpdateViewModel: AppUpdateViewModel,
    appLanguage: AppLanguage,
    onAppLanguageChange: (AppLanguage) -> Unit
) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.REMOTE) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val savedTvs by viewModel.savedTvs.collectAsState()
    val activeTv by viewModel.activeTv.collectAsState()
    val connectionState by viewModel.connectionState.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val discoveredTvs by viewModel.discoveredTvs.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val hasScannedOnce by viewModel.hasScannedOnce.collectAsState()
    val isWaking by viewModel.isWaking.collectAsState()
    val isAddingManualTv by viewModel.isAddingManualTv.collectAsState()
    val hasLocalNetworkPermission by viewModel.hasLocalNetworkPermission.collectAsState()
    val controlMode by viewModel.controlMode.collectAsState()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
    val deviceHapticsEnabled by viewModel.deviceHapticsEnabled.collectAsState()
    val autoReconnect by viewModel.autoReconnect.collectAsState()
    val themePreference by viewModel.themePreference.collectAsState()
    val updateUiState by appUpdateViewModel.uiState.collectAsState()
    val initialInstallPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        context.packageManager.canRequestPackageInstalls()
    var canInstallPackages by remember {
        mutableStateOf(initialInstallPermission)
    }

    val onDownloadedApk: (File) -> Unit = { apkFile ->
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.updates",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }

    var hasPromptedPermissionOnce by rememberSaveable { mutableStateOf(false) }
    var deniedWithoutRationale by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(currentDestination, viewModel) {
        if (currentDestination == AppDestinations.APPS) {
            viewModel.refreshAppStatuses()
        }
    }

    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onAppResumed()
        if (!granted && Build.VERSION.SDK_INT >= 37) {
            val activity = context as? Activity
            val canShowRationale = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.ACCESS_LOCAL_NETWORK
                )
            deniedWithoutRationale = !canShowRationale
        } else if (granted) {
            deniedWithoutRationale = false
        }
    }

    val requestLocalNetworkPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 37) {
            if (deniedWithoutRationale) {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                )
                context.startActivity(intent)
            } else {
                localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            }
        } else {
            viewModel.onAppResumed()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppResumed()
                    canInstallPackages =
                        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                            context.packageManager.canRequestPackageInstalls()
                }
                Lifecycle.Event.ON_STOP -> {
                    if ((context as? Activity)?.isChangingConfigurations != true) {
                        viewModel.onAppBackgrounded()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hasLocalNetworkPermission) {
        if (!hasLocalNetworkPermission && !hasPromptedPermissionOnce && Build.VERSION.SDK_INT >= 37) {
            hasPromptedPermissionOnce = true
            localNetworkPermissionLauncher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val navigateToDevices: () -> Unit = {
        currentDestination = AppDestinations.DEVICES
        if (hasLocalNetworkPermission && !hasScannedOnce && !isScanning && savedTvs.isEmpty()) {
            viewModel.scanForTvs()
        }
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach { destination ->
                item(
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.labelRes)
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) },
                    selected = destination == currentDestination,
                    onClick = {
                        if (hapticsEnabled) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        }
                        currentDestination = destination
                    }
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (currentDestination) {
                AppDestinations.REMOTE -> RemoteScreen(
                    activeTv = activeTv,
                    connectionState = connectionState,
                    controlMode = controlMode,
                    hapticsEnabled = hapticsEnabled,
                    isWaking = isWaking,
                    hasLocalNetworkPermission = hasLocalNetworkPermission,
                    onRequestLocalNetworkPermission = requestLocalNetworkPermission,
                    onControlModeChange = viewModel::setControlMode,
                    onPowerClick = viewModel::handlePowerButton,
                    onSendKey = { key -> viewModel.sendKey(key) },
                    onSendText = viewModel::sendTextToTv,
                    onMouseMove = viewModel::sendMouseMove,
                    onMouseClick = viewModel::sendMouseClick,
                    onReconnect = viewModel::reconnectActiveTv,
                    onWakeTv = viewModel::wakeTv,
                    onNavigateToDevices = navigateToDevices
                )

                AppDestinations.APPS -> AppsScreen(
                    activeTv = activeTv,
                    connectionState = connectionState,
                    installedApps = installedApps,
                    onRefreshApps = viewModel::refreshApps,
                    onLaunchApp = viewModel::launchApp,
                    onNavigateToDevices = navigateToDevices
                )

                AppDestinations.DEVICES -> DevicesScreen(
                    savedTvs = savedTvs,
                    activeTv = activeTv,
                    discoveredTvs = discoveredTvs,
                    connectionState = connectionState,
                    isScanning = isScanning,
                    hasScannedOnce = hasScannedOnce,
                    isWaking = isWaking,
                    isAddingManualTv = isAddingManualTv,
                    hasLocalNetworkPermission = hasLocalNetworkPermission,
                    onRequestLocalNetworkPermission = requestLocalNetworkPermission,
                    onScanNetwork = viewModel::scanForTvs,
                    onConnectDiscovered = viewModel::connectToDiscoveredTv,
                    onAddManualTv = viewModel::addAndConnectManualTv,
                    onSelectAndConnect = viewModel::selectAndConnectTv,
                    onDisconnect = viewModel::disconnect,
                    onWakeTv = viewModel::wakeTv,
                    onRenameTv = viewModel::renameTv,
                    onUpdateMac = viewModel::updateMacAddress,
                    onRemoveTv = viewModel::removeTv
                )

                AppDestinations.SETTINGS -> SettingsScreen(
                    appLanguage = appLanguage,
                    themePreference = themePreference,
                    hapticsEnabled = hapticsEnabled,
                    deviceHapticsEnabled = deviceHapticsEnabled,
                    autoReconnect = autoReconnect,
                    defaultControlMode = controlMode,
                    updateUiState = updateUiState,
                    canInstallPackages = canInstallPackages,
                    onAppLanguageChange = onAppLanguageChange,
                    onThemeChange = viewModel::setThemePreference,
                    onHapticsChange = viewModel::setHapticsEnabled,
                    onOpenSystemHapticsSettings = {
                        context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                    },
                    onAutoReconnectChange = viewModel::setAutoReconnect,
                    onControlModeChange = viewModel::setControlMode,
                    onAutoUpdateCheckChange = appUpdateViewModel::setAutoCheckEnabled,
                    onCheckForUpdates = appUpdateViewModel::checkNow,
                    onDownloadAndInstallUpdate = {
                        appUpdateViewModel.downloadAndInstall(onDownloadedApk)
                    },
                    onRequestInstallPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}
