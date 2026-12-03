package com.example.freetvremote.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.freetvremote.model.ConnectionState
import com.example.freetvremote.model.DiscoveredTv
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.network.WakeOnLan
import com.example.freetvremote.ui.components.LocalNetworkPermissionCard
import com.example.freetvremote.ui.theme.StatusConnectedGreen
import com.example.freetvremote.ui.theme.StatusPairingAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    savedTvs: List<SamsungTv>,
    activeTv: SamsungTv?,
    discoveredTvs: List<DiscoveredTv>,
    connectionState: ConnectionState,
    isScanning: Boolean,
    hasScannedOnce: Boolean,
    isWaking: Boolean,
    isAddingManualTv: Boolean,
    hasLocalNetworkPermission: Boolean,
    onRequestLocalNetworkPermission: () -> Unit,
    onScanNetwork: () -> Unit,
    onConnectDiscovered: (DiscoveredTv) -> Unit,
    onAddManualTv: (ip: String, name: String, mac: String, useSsl: Boolean) -> Unit,
    onSelectAndConnect: (SamsungTv) -> Unit,
    onDisconnect: () -> Unit,
    onWakeTv: (SamsungTv) -> Unit,
    onRenameTv: (tvId: String, newName: String) -> Unit,
    onUpdateMac: (tvId: String, mac: String) -> Unit,
    onRemoveTv: (tvId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTv by remember { mutableStateOf<SamsungTv?>(null) }

    if (showAddDialog) {
        AddManualTvDialog(
            isSubmitting = isAddingManualTv,
            onDismiss = { showAddDialog = false },
            onAdd = { ip, name, mac, useSsl ->
                onAddManualTv(ip, name, mac, useSsl)
                showAddDialog = false
            }
        )
    }

    editingTv?.let { tv ->
        EditTvDialog(
            tv = tv,
            onDismiss = { editingTv = null },
            onSave = { newName, newMac ->
                if (newName.isNotBlank() && newName.trim() != tv.name) {
                    onRenameTv(tv.id, newName)
                }
                if (newMac.trim() != tv.macAddress) {
                    onUpdateMac(tv.id, newMac)
                }
                editingTv = null
            }
        )
    }

    val connectedTvId = (connectionState as? ConnectionState.Connected)?.tv?.id
    val connectingTvId = (connectionState as? ConnectionState.Connecting)?.tv?.id
    val pairingTvId = (connectionState as? ConnectionState.PairingRequired)?.tv?.id

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(com.example.freetvremote.R.string.samsung_tvs)) }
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
            if (!hasLocalNetworkPermission) {
                item {
                    LocalNetworkPermissionCard(
                        onGrantPermission = onRequestLocalNetworkPermission
                    )
                }
            }

            // Action bar: Scan Network + Add by IP
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onScanNetwork,
                        enabled = !isScanning,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(com.example.freetvremote.R.string.scanning))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(com.example.freetvremote.R.string.scan_wifi))
                        }
                    }

                    FilledTonalButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(com.example.freetvremote.R.string.add_by_ip))
                    }
                }
            }

            // Discovered TVs section
            if (discoveredTvs.isNotEmpty() || hasScannedOnce) {
                item {
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.discovered_on_network),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (discoveredTvs.isEmpty() && !isScanning) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            )
                        ) {
                            Text(
                                text = stringResource(com.example.freetvremote.R.string.no_discovered_tvs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(discoveredTvs, key = { "disc-${it.id}-${it.ip}" }) { tv ->
                        val isSaved = savedTvs.any { it.id == tv.id || it.ip == tv.ip }
                        val isConnected = connectedTvId == tv.id
                        DiscoveredTvCard(
                            tv = tv,
                            isSaved = isSaved,
                            isConnected = isConnected,
                            onConnect = { onConnectDiscovered(tv) }
                        )
                    }
                }
            }

            // Saved TVs section
            item {
                Text(
                    text = stringResource(com.example.freetvremote.R.string.saved_tvs),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (savedTvs.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = stringResource(com.example.freetvremote.R.string.no_saved_tvs),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(com.example.freetvremote.R.string.no_saved_tvs_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(savedTvs, key = { it.id }) { tv ->
                    SavedTvCard(
                        tv = tv,
                        isActive = activeTv?.id == tv.id,
                        isConnected = connectedTvId == tv.id,
                        isConnecting = connectingTvId == tv.id,
                        isPairing = pairingTvId == tv.id,
                        isWaking = isWaking,
                        onConnect = { onSelectAndConnect(tv) },
                        onDisconnect = onDisconnect,
                        onWake = { onWakeTv(tv) },
                        onEdit = { editingTv = tv },
                        onDelete = { onRemoveTv(tv.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveredTvCard(
    tv: DiscoveredTv,
    isSaved: Boolean,
    isConnected: Boolean,
    onConnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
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
                    text = tv.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(tv.ip)
                        if (tv.modelName.isNotBlank()) append(" • ${tv.modelName}")
                        if (isSaved) append(" • ${stringResource(com.example.freetvremote.R.string.saved)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isConnected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = StatusConnectedGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.active),
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusConnectedGreen
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onConnect,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(com.example.freetvremote.R.string.connect))
                }
            }
        }
    }
}

@Composable
private fun SavedTvCard(
    tv: SamsungTv,
    isActive: Boolean,
    isConnected: Boolean,
    isConnecting: Boolean,
    isPairing: Boolean,
    isWaking: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onWake: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val hasMac = WakeOnLan.isValidMac(tv.macAddress)
    val borderColor = when {
        isConnected -> StatusConnectedGreen.copy(alpha = 0.65f)
        isPairing -> StatusPairingAmber.copy(alpha = 0.65f)
        isActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = if (isConnected) StatusConnectedGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tv.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${tv.ip} • ${tv.displayModel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(com.example.freetvremote.R.string.edit_tv)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(com.example.freetvremote.R.string.remove_tv),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            // Metadata line
            Text(
                text = buildString {
                    append(if (!tv.token.isNullOrBlank()) stringResource(com.example.freetvremote.R.string.paired) else stringResource(com.example.freetvremote.R.string.pairing_required))
                    append(" • ")
                    append(if (tv.useSsl) "WSS :8002" else "WS :8001")
                    if (hasMac) append(" • MAC ${tv.macAddress}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isConnected) {
                    OutlinedButton(
                        onClick = onDisconnect,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(com.example.freetvremote.R.string.disconnect))
                    }
                } else {
                    Button(
                        onClick = onConnect,
                        enabled = !isConnecting,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(com.example.freetvremote.R.string.connecting))
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPairing) stringResource(com.example.freetvremote.R.string.accept_on_tv) else stringResource(com.example.freetvremote.R.string.connect))
                        }
                    }
                }

                if (hasMac && !isConnected) {
                    FilledTonalButton(
                        onClick = onWake,
                        enabled = !isWaking,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isWaking) stringResource(com.example.freetvremote.R.string.waking) else stringResource(com.example.freetvremote.R.string.wake_wol))
                    }
                }
            }
        }
    }
}

@Composable
private fun AddManualTvDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onAdd: (ip: String, name: String, mac: String, useSsl: Boolean) -> Unit
) {
    var ip by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var useSsl by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(com.example.freetvremote.R.string.add_samsung_tv_by_ip)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text(stringResource(com.example.freetvremote.R.string.tv_ip_address)) },
                    placeholder = { Text("192.168.1.50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(com.example.freetvremote.R.string.friendly_name)) },
                    placeholder = { Text(stringResource(com.example.freetvremote.R.string.living_room_tv)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text(stringResource(com.example.freetvremote.R.string.mac_address_wol)) },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.encrypted_websocket),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(com.example.freetvremote.R.string.recommended_samsung_tvs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useSsl,
                        onCheckedChange = { useSsl = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = ip.isNotBlank() && !isSubmitting,
                onClick = { onAdd(ip, name, mac, useSsl) }
            ) {
                Text(if (isSubmitting) stringResource(com.example.freetvremote.R.string.probing) else stringResource(com.example.freetvremote.R.string.connect))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(com.example.freetvremote.R.string.cancel))
            }
        }
    )
}

@Composable
private fun EditTvDialog(
    tv: SamsungTv,
    onDismiss: () -> Unit,
    onSave: (name: String, mac: String) -> Unit
) {
    var name by remember { mutableStateOf(tv.name) }
    var mac by remember { mutableStateOf(tv.macAddress) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(com.example.freetvremote.R.string.edit_tv_details)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(com.example.freetvremote.R.string.tv_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text(stringResource(com.example.freetvremote.R.string.mac_address_wol_label)) },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(name, mac) }
            ) {
                Text(stringResource(com.example.freetvremote.R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(com.example.freetvremote.R.string.cancel))
            }
        }
    )
}
