package com.example.freetvremote.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.freetvremote.model.ConnectionState
import com.example.freetvremote.model.ControlMode
import com.example.freetvremote.model.SamsungKey
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.network.WakeOnLan
import com.example.freetvremote.ui.components.DPadControl
import com.example.freetvremote.ui.components.LocalNetworkPermissionCard
import com.example.freetvremote.ui.components.MediaPlaybackStrip
import com.example.freetvremote.ui.components.NumpadControl
import com.example.freetvremote.ui.components.TopHardwareRow
import com.example.freetvremote.ui.components.TouchpadControl
import com.example.freetvremote.ui.components.TvStatusPill
import com.example.freetvremote.ui.components.TvTextInputDialog
import com.example.freetvremote.ui.components.VolumeChannelSection
import com.example.freetvremote.ui.theme.FreetvremoteTheme
import com.example.freetvremote.ui.theme.StatusPairingAmber

@Composable
fun RemoteScreen(
    activeTv: SamsungTv?,
    connectionState: ConnectionState,
    controlMode: ControlMode,
    hapticsEnabled: Boolean,
    isWaking: Boolean,
    hasLocalNetworkPermission: Boolean,
    onRequestLocalNetworkPermission: () -> Unit,
    onControlModeChange: (ControlMode) -> Unit,
    onPowerClick: () -> Unit,
    onSendKey: (SamsungKey) -> Unit,
    onSendText: (text: String, finishInput: Boolean) -> Unit,
    onMouseMove: (dx: Int, dy: Int) -> Unit,
    onMouseClick: () -> Unit,
    onReconnect: () -> Unit,
    onWakeTv: (SamsungTv) -> Unit,
    onNavigateToDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showTextDialog by remember { mutableStateOf(false) }

    if (showTextDialog) {
        TvTextInputDialog(
            onDismiss = { showTextDialog = false },
            onSendText = onSendText,
            onSendKey = onSendKey
        )
    }

    val isConnected = connectionState is ConnectionState.Connected
    val hasMac = activeTv != null && WakeOnLan.isValidMac(activeTv.macAddress)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            val wideLandscape = maxWidth >= 600.dp && maxWidth > maxHeight
            if (wideLandscape) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 1100.dp)
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RemoteHeader(
                            activeTv = activeTv,
                            connectionState = connectionState,
                            onNavigateToDevices = onNavigateToDevices,
                            onShowTextDialog = { showTextDialog = true },
                            modifier = Modifier.weight(1.1f)
                        )
                        ControlModeSelector(
                            controlMode = controlMode,
                            onControlModeChange = onControlModeChange,
                            modifier = Modifier.weight(1.35f)
                        )
                    }

                    RemoteConnectionBanners(
                        activeTv = activeTv,
                        connectionState = connectionState,
                        hasMac = hasMac,
                        hasLocalNetworkPermission = hasLocalNetworkPermission,
                        isWaking = isWaking,
                        onGrantPermission = onRequestLocalNetworkPermission,
                        onFindTvs = onNavigateToDevices,
                        onReconnect = onReconnect,
                        onWakeTv = onWakeTv
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrimaryControlSurface(
                                controlMode = controlMode,
                                hapticsEnabled = hapticsEnabled,
                                onSendKey = onSendKey,
                                onMouseMove = onMouseMove,
                                onMouseClick = onMouseClick,
                                compact = true
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TopHardwareRow(
                                isConnected = isConnected,
                                hasMacForWake = hasMac,
                                hapticsEnabled = hapticsEnabled,
                                onPowerClick = onPowerClick,
                                onKeyClick = onSendKey
                            )
                            VolumeChannelSection(
                                hapticsEnabled = hapticsEnabled,
                                onKey = onSendKey
                            )
                            MediaPlaybackStrip(
                                hapticsEnabled = hapticsEnabled,
                                onKey = onSendKey
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        RemoteHeader(
                            activeTv = activeTv,
                            connectionState = connectionState,
                            onNavigateToDevices = onNavigateToDevices,
                            onShowTextDialog = { showTextDialog = true }
                        )
                        RemoteConnectionBanners(
                            activeTv = activeTv,
                            connectionState = connectionState,
                            hasMac = hasMac,
                            hasLocalNetworkPermission = hasLocalNetworkPermission,
                            isWaking = isWaking,
                            onGrantPermission = onRequestLocalNetworkPermission,
                            onFindTvs = onNavigateToDevices,
                            onReconnect = onReconnect,
                            onWakeTv = onWakeTv
                        )
                        TopHardwareRow(
                            isConnected = isConnected,
                            hasMacForWake = hasMac,
                            hapticsEnabled = hapticsEnabled,
                            onPowerClick = onPowerClick,
                            onKeyClick = onSendKey
                        )
                        ControlModeSelector(
                            controlMode = controlMode,
                            onControlModeChange = onControlModeChange
                        )
                        PrimaryControlSurface(
                            controlMode = controlMode,
                            hapticsEnabled = hapticsEnabled,
                            onSendKey = onSendKey,
                            onMouseMove = onMouseMove,
                            onMouseClick = onMouseClick,
                            compact = false
                        )
                        VolumeChannelSection(
                            hapticsEnabled = hapticsEnabled,
                            onKey = onSendKey
                        )
                        MediaPlaybackStrip(
                            hapticsEnabled = hapticsEnabled,
                            onKey = onSendKey
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteHeader(
    activeTv: SamsungTv?,
    connectionState: ConnectionState,
    onNavigateToDevices: () -> Unit,
    onShowTextDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TvStatusPill(
            activeTv = activeTv,
            connectionState = connectionState,
            onClick = onNavigateToDevices,
            modifier = Modifier.weight(1f)
        )

        FilledTonalIconButton(
            onClick = onShowTextDialog,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Keyboard,
                contentDescription = stringResource(com.example.freetvremote.R.string.send_text_content_description)
            )
        }
    }
}

@Composable
private fun RemoteConnectionBanners(
    activeTv: SamsungTv?,
    connectionState: ConnectionState,
    hasMac: Boolean,
    hasLocalNetworkPermission: Boolean,
    isWaking: Boolean,
    onGrantPermission: () -> Unit,
    onFindTvs: () -> Unit,
    onReconnect: () -> Unit,
    onWakeTv: (SamsungTv) -> Unit
) {
    val showOfflineBanner = hasLocalNetworkPermission &&
        activeTv != null &&
        (connectionState is ConnectionState.Error || connectionState is ConnectionState.Disconnected)
    val showAnyBanner = !hasLocalNetworkPermission ||
        (hasLocalNetworkPermission && activeTv == null) ||
        connectionState is ConnectionState.PairingRequired ||
        showOfflineBanner

    AnimatedVisibility(visible = showAnyBanner) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!hasLocalNetworkPermission) {
                LocalNetworkPermissionCard(onGrantPermission = onGrantPermission)
            }
            if (hasLocalNetworkPermission && activeTv == null) {
                EmptyTvBanner(onFindTvs = onFindTvs)
            }
            if (connectionState is ConnectionState.PairingRequired) {
                PairingRequiredBanner()
            }
            if (showOfflineBanner) {
                val errorMsg = (connectionState as? ConnectionState.Error)?.message
                OfflineBanner(
                    message = errorMsg ?: stringResource(com.example.freetvremote.R.string.not_connected_to, activeTv.name),
                    hasMac = hasMac,
                    isWaking = isWaking,
                    onReconnect = onReconnect,
                    onWake = { onWakeTv(activeTv) }
                )
            }
        }
    }
}

@Composable
private fun ControlModeSelector(
    controlMode: ControlMode,
    onControlModeChange: (ControlMode) -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        ControlMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = ControlMode.entries.size
                ),
                selected = controlMode == mode,
                onClick = { onControlModeChange(mode) }
            ) {
                Text(
                    text = stringResource(mode.labelRes),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun PrimaryControlSurface(
    controlMode: ControlMode,
    hapticsEnabled: Boolean,
    onSendKey: (SamsungKey) -> Unit,
    onMouseMove: (dx: Int, dy: Int) -> Unit,
    onMouseClick: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    when (controlMode) {
        ControlMode.DPAD -> DPadControl(
            hapticsEnabled = hapticsEnabled,
            onKey = onSendKey,
            compact = compact,
            modifier = modifier
        )

        ControlMode.TOUCHPAD -> TouchpadControl(
            hapticsEnabled = hapticsEnabled,
            onMouseMove = onMouseMove,
            onMouseClick = onMouseClick,
            onKey = onSendKey,
            compact = compact,
            modifier = modifier
        )

        ControlMode.NUMPAD -> NumpadControl(
            hapticsEnabled = hapticsEnabled,
            onKey = onSendKey,
            modifier = modifier
        )
    }
}

@Composable
private fun EmptyTvBanner(onFindTvs: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(com.example.freetvremote.R.string.connect_samsung_tv),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(com.example.freetvremote.R.string.scan_wifi_or_enter_ip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onFindTvs,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(com.example.freetvremote.R.string.find_tv))
            }
        }
    }
}

@Composable
private fun PairingRequiredBanner() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = StatusPairingAmber.copy(alpha = 0.14f)
        ),
        border = BorderStroke(1.dp, StatusPairingAmber.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                tint = StatusPairingAmber,
                modifier = Modifier.size(26.dp)
            )
            Column {
                Text(
                    text = stringResource(com.example.freetvremote.R.string.check_tv_screen),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(com.example.freetvremote.R.string.pairing_allow_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OfflineBanner(
    message: String,
    hasMac: Boolean,
    isWaking: Boolean,
    onReconnect: () -> Unit,
    onWake: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onReconnect,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(com.example.freetvremote.R.string.reconnect))
                }

                if (hasMac) {
                    OutlinedButton(
                        onClick = onWake,
                        enabled = !isWaking,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isWaking) stringResource(com.example.freetvremote.R.string.waking) else stringResource(com.example.freetvremote.R.string.wake_tv))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RemoteScreenPreview() {
    val tv = SamsungTv(
        id = "tv1",
        name = "Living Room QN90C",
        ip = "192.168.1.42",
        modelName = "QN65S90CAFXZA",
        macAddress = "AA:BB:CC:11:22:33"
    )
    FreetvremoteTheme {
        RemoteScreen(
            activeTv = tv,
            connectionState = ConnectionState.Connected(tv),
            controlMode = ControlMode.DPAD,
            hapticsEnabled = true,
            isWaking = false,
            hasLocalNetworkPermission = true,
            onRequestLocalNetworkPermission = {},
            onControlModeChange = {},
            onPowerClick = {},
            onSendKey = {},
            onSendText = { _, _ -> },
            onMouseMove = { _, _ -> },
            onMouseClick = {},
            onReconnect = {},
            onWakeTv = {},
            onNavigateToDevices = {}
        )
    }
}
