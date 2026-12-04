package com.example.freetvremote.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.freetvremote.model.AppLanguage
import com.example.freetvremote.model.ControlMode
import com.example.freetvremote.model.ThemePreference
import com.example.freetvremote.ui.AppUpdateUiState
import com.example.freetvremote.ui.theme.FreetvremoteTheme
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appLanguage: AppLanguage,
    themePreference: ThemePreference,
    hapticsEnabled: Boolean,
    deviceHapticsEnabled: Boolean,
    autoReconnect: Boolean,
    defaultControlMode: ControlMode,
    updateUiState: AppUpdateUiState,
    canInstallPackages: Boolean,
    onAppLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onOpenSystemHapticsSettings: () -> Unit,
    onAutoReconnectChange: (Boolean) -> Unit,
    onControlModeChange: (ControlMode) -> Unit,
    onAutoUpdateCheckChange: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var languageMenuExpanded by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(com.example.freetvremote.R.string.settings_title)) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.appearance),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        ExposedDropdownMenuBox(
                            expanded = languageMenuExpanded,
                            onExpandedChange = { languageMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = stringResource(appLanguage.labelRes),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(com.example.freetvremote.R.string.app_language)) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = languageMenuExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = languageMenuExpanded,
                                onDismissRequest = { languageMenuExpanded = false }
                            ) {
                                AppLanguage.entries.forEach { language ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(language.labelRes)) },
                                        onClick = {
                                            languageMenuExpanded = false
                                            onAppLanguageChange(language)
                                        }
                                    )
                                }
                            }
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemePreference.entries.forEachIndexed { index, pref ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemePreference.entries.size
                                    ),
                                    selected = themePreference == pref,
                                    onClick = { onThemeChange(pref) }
                                ) {
                                    Text(stringResource(pref.labelRes))
                                }
                            }
                        }

                        Text(
                            text = stringResource(com.example.freetvremote.R.string.default_remote_layout),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ControlMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ControlMode.entries.size
                                    ),
                                    selected = defaultControlMode == mode,
                                    onClick = { onControlModeChange(mode) }
                                ) {
                                    Text(stringResource(mode.labelRes))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.behavior),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        ToggleSettingRow(
                            title = stringResource(com.example.freetvremote.R.string.haptic_feedback),
                            subtitle = if (deviceHapticsEnabled) {
                                stringResource(com.example.freetvremote.R.string.haptic_feedback_enabled)
                            } else {
                                stringResource(com.example.freetvremote.R.string.haptic_feedback_disabled)
                            },
                            checked = hapticsEnabled,
                            enabled = deviceHapticsEnabled,
                            onCheckedChange = onHapticsChange
                        )
                        if (!deviceHapticsEnabled) {
                            TextButton(onClick = onOpenSystemHapticsSettings) {
                                Text(stringResource(com.example.freetvremote.R.string.open_haptics_settings))
                            }
                        }

                        ToggleSettingRow(
                            title = stringResource(com.example.freetvremote.R.string.auto_reconnect),
                            subtitle = stringResource(com.example.freetvremote.R.string.auto_reconnect_description),
                            checked = autoReconnect,
                            onCheckedChange = onAutoReconnectChange
                        )
                    }
                }
            }

            item {
                AppUpdateSettingsCard(
                    updateUiState = updateUiState,
                    canInstallPackages = canInstallPackages,
                    onAutoUpdateCheckChange = onAutoUpdateCheckChange,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadAndInstallUpdate = onDownloadAndInstallUpdate,
                    onRequestInstallPermission = onRequestInstallPermission
                )
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(com.example.freetvremote.R.string.samsung_setup_tips),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.tip_same_wifi),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.tip_pairing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.tip_wol),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdateSettingsCard(
    updateUiState: AppUpdateUiState,
    canInstallPackages: Boolean,
    onAutoUpdateCheckChange: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onRequestInstallPermission: () -> Unit
) {
    val snapshot = updateUiState.snapshot
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(com.example.freetvremote.R.string.app_updates),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(
                    com.example.freetvremote.R.string.installed_app_version,
                    com.example.freetvremote.BuildConfig.VERSION_NAME
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val statusText = when {
                updateUiState.actionFailed -> stringResource(com.example.freetvremote.R.string.update_action_failed)
                snapshot.lastCheckFailed -> stringResource(com.example.freetvremote.R.string.update_check_failed)
                snapshot.updateAvailable -> stringResource(
                    com.example.freetvremote.R.string.update_available,
                    snapshot.releaseVersion.orEmpty()
                )
                snapshot.releaseVersion != null -> stringResource(com.example.freetvremote.R.string.update_up_to_date)
                else -> stringResource(com.example.freetvremote.R.string.update_not_checked)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium
            )

            snapshot.lastCheckedMs?.let { checkedAt ->
                Text(
                    text = stringResource(
                        com.example.freetvremote.R.string.update_last_checked,
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                            .format(Date(checkedAt))
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ToggleSettingRow(
                title = stringResource(com.example.freetvremote.R.string.check_updates_daily),
                subtitle = stringResource(com.example.freetvremote.R.string.check_updates_daily_description),
                checked = snapshot.autoCheckEnabled,
                onCheckedChange = onAutoUpdateCheckChange
            )

            Button(
                onClick = onCheckForUpdates,
                enabled = !updateUiState.isChecking && !updateUiState.isDownloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(
                        if (updateUiState.isChecking) {
                            com.example.freetvremote.R.string.checking_for_updates
                        } else {
                            com.example.freetvremote.R.string.check_for_updates
                        }
                    )
                )
            }

            if (snapshot.updateAvailable) {
                snapshot.releaseName?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall)
                }
                snapshot.releaseNotes?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canInstallPackages) {
                    Button(
                        onClick = onDownloadAndInstallUpdate,
                        enabled = !updateUiState.isChecking && !updateUiState.isDownloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                if (updateUiState.isDownloading) {
                                    com.example.freetvremote.R.string.downloading_update
                                } else {
                                    com.example.freetvremote.R.string.download_and_install_update
                                }
                            )
                        )
                    }
                } else {
                    TextButton(
                        onClick = onRequestInstallPermission,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(com.example.freetvremote.R.string.allow_app_installs))
                    }
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.install_permission_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    FreetvremoteTheme {
        SettingsScreen(
            appLanguage = AppLanguage.SYSTEM,
            themePreference = ThemePreference.SYSTEM,
            hapticsEnabled = true,
            deviceHapticsEnabled = true,
            autoReconnect = true,
            defaultControlMode = ControlMode.DPAD,
            updateUiState = AppUpdateUiState(),
            canInstallPackages = true,
            onAppLanguageChange = {},
            onThemeChange = {},
            onHapticsChange = {},
            onOpenSystemHapticsSettings = {},
            onAutoReconnectChange = {},
            onControlModeChange = {},
            onAutoUpdateCheckChange = {},
            onCheckForUpdates = {},
            onDownloadAndInstallUpdate = {},
            onRequestInstallPermission = {}
        )
    }
}
