package com.example.freetvremote.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SettingsInputHdmi
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.example.freetvremote.model.ConnectionState
import com.example.freetvremote.model.SamsungKey
import com.example.freetvremote.model.SamsungTv
import com.example.freetvremote.ui.theme.PowerRed
import com.example.freetvremote.ui.theme.StatusConnectedGreen
import com.example.freetvremote.ui.theme.StatusPairingAmber
import com.example.freetvremote.ui.theme.TvColorBlue
import com.example.freetvremote.ui.theme.TvColorGreen
import com.example.freetvremote.ui.theme.TvColorRed
import com.example.freetvremote.ui.theme.TvColorYellow
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun HapticFeedback.triggerIfEnabled(enabled: Boolean) {
    if (enabled) {
        performHapticFeedback(HapticFeedbackType.VirtualKey)
    }
}

@Composable
fun TvStatusPill(
    activeTv: SamsungTv?,
    connectionState: ConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (dotColor, statusText, isConnecting) = when (connectionState) {
        is ConnectionState.Connected -> Triple(StatusConnectedGreen, stringResource(com.example.freetvremote.R.string.status_connected), false)
        is ConnectionState.Connecting -> Triple(MaterialTheme.colorScheme.primary, stringResource(com.example.freetvremote.R.string.status_connecting), true)
        is ConnectionState.PairingRequired -> Triple(StatusPairingAmber, stringResource(com.example.freetvremote.R.string.status_allow_on_tv), false)
        is ConnectionState.Error -> Triple(MaterialTheme.colorScheme.error, stringResource(com.example.freetvremote.R.string.status_offline), false)
        ConnectionState.Disconnected -> Triple(
            MaterialTheme.colorScheme.onSurfaceVariant,
            if (activeTv == null) stringResource(com.example.freetvremote.R.string.status_no_tv) else stringResource(com.example.freetvremote.R.string.status_disconnected),
            false
        )
    }

    val animatedDotColor by animateColorAsState(targetValue = dotColor, label = "statusDot")

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(animatedDotColor)
                )
            }

            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = activeTv?.name ?: stringResource(com.example.freetvremote.R.string.select_samsung_tv),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (activeTv != null) "$statusText • ${activeTv.ip}" else stringResource(com.example.freetvremote.R.string.tap_to_scan_or_add),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Rounded.SwapHoriz,
                contentDescription = stringResource(com.example.freetvremote.R.string.switch_tv),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun TopHardwareRow(
    isConnected: Boolean,
    hasMacForWake: Boolean,
    hapticsEnabled: Boolean,
    onPowerClick: () -> Unit,
    onKeyClick: (SamsungKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Power / Wake button
        Surface(
            onClick = {
                haptic.triggerIfEnabled(hapticsEnabled)
                onPowerClick()
            },
            shape = CircleShape,
            color = if (isConnected) PowerRed.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp,
                if (isConnected) PowerRed.copy(alpha = 0.55f)
                else if (hasMacForWake) StatusConnectedGreen.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            ),
            modifier = Modifier.size(52.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = if (isConnected) stringResource(com.example.freetvremote.R.string.power) else stringResource(com.example.freetvremote.R.string.wake_tv),
                    tint = if (isConnected) PowerRed else if (hasMacForWake) StatusConnectedGreen else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        QuickPillKey(
            icon = Icons.Rounded.SettingsInputHdmi,
            label = stringResource(com.example.freetvremote.R.string.source),
            hapticsEnabled = hapticsEnabled,
            onClick = { onKeyClick(SamsungKey.SOURCE) }
        )

        QuickPillKey(
            icon = Icons.Rounded.Home,
            label = stringResource(com.example.freetvremote.R.string.home),
            hapticsEnabled = hapticsEnabled,
            onClick = { onKeyClick(SamsungKey.HOME) }
        )

        QuickPillKey(
            icon = Icons.Rounded.Menu,
            label = stringResource(com.example.freetvremote.R.string.menu),
            hapticsEnabled = hapticsEnabled,
            onClick = { onKeyClick(SamsungKey.MENU) }
        )

        QuickPillKey(
            icon = Icons.Rounded.Info,
            label = stringResource(com.example.freetvremote.R.string.info),
            hapticsEnabled = hapticsEnabled,
            onClick = { onKeyClick(SamsungKey.INFO) }
        )
    }
}

@Composable
private fun QuickPillKey(
    icon: ImageVector,
    label: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FilledTonalIconButton(
            onClick = {
                haptic.triggerIfEnabled(hapticsEnabled)
                onClick()
            },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DPadControl(
    hapticsEnabled: Boolean,
    onKey: (SamsungKey) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val padSize = if (compact) 190.dp else 246.dp
    val directionInset = if (compact) 8.dp else 12.dp
    val directionWidth = if (compact) 78.dp else 96.dp
    val directionHeight = if (compact) 50.dp else 62.dp
    val centerButtonSize = if (compact) 68.dp else 86.dp
    val actionButtonHeight = if (compact) 42.dp else 46.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        Box(
            modifier = Modifier.size(padSize),
            contentAlignment = Alignment.Center
        ) {
            // Outer sculpted ring
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                tonalElevation = 4.dp
            ) {}

            // Subtle radial sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                MaterialTheme.colorScheme.surfaceContainer
                            )
                        )
                    )
            )

            // Up
            RepeatableIconPad(
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(com.example.freetvremote.R.string.up),
                hapticsEnabled = hapticsEnabled,
                onTrigger = { onKey(SamsungKey.UP) },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = directionInset)
                    .size(width = directionWidth, height = directionHeight)
            )

            // Down
            RepeatableIconPad(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(com.example.freetvremote.R.string.down),
                hapticsEnabled = hapticsEnabled,
                onTrigger = { onKey(SamsungKey.DOWN) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = directionInset)
                    .size(width = directionWidth, height = directionHeight)
            )

            // Left
            RepeatableIconPad(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = stringResource(com.example.freetvremote.R.string.left),
                hapticsEnabled = hapticsEnabled,
                onTrigger = { onKey(SamsungKey.LEFT) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = directionInset)
                    .size(width = directionHeight, height = directionWidth)
            )

            // Right
            RepeatableIconPad(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(com.example.freetvremote.R.string.right),
                hapticsEnabled = hapticsEnabled,
                onTrigger = { onKey(SamsungKey.RIGHT) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = directionInset)
                    .size(width = directionHeight, height = directionWidth)
            )

            // Center OK button
            Surface(
                onClick = {
                    haptic.triggerIfEnabled(hapticsEnabled)
                    onKey(SamsungKey.ENTER)
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                tonalElevation = 6.dp,
                modifier = Modifier.size(centerButtonSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Action strip directly under D-Pad: Back, Tools, Exit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecondaryActionButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = stringResource(com.example.freetvremote.R.string.back),
                hapticsEnabled = hapticsEnabled,
                onClick = { onKey(SamsungKey.BACK) },
                modifier = Modifier.weight(1f),
                height = actionButtonHeight
            )
            SecondaryActionButton(
                icon = Icons.Rounded.Tv,
                label = stringResource(com.example.freetvremote.R.string.guide),
                hapticsEnabled = hapticsEnabled,
                onClick = { onKey(SamsungKey.GUIDE) },
                modifier = Modifier.weight(1f),
                height = actionButtonHeight
            )
            SecondaryActionButton(
                icon = Icons.Rounded.Close,
                label = stringResource(com.example.freetvremote.R.string.exit),
                hapticsEnabled = hapticsEnabled,
                onClick = { onKey(SamsungKey.EXIT) },
                modifier = Modifier.weight(1f),
                height = actionButtonHeight
            )
        }
    }
}

@Composable
private fun RepeatableIconPad(
    icon: ImageVector,
    contentDescription: String,
    hapticsEnabled: Boolean,
    onTrigger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnTrigger by rememberUpdatedState(onTrigger)
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            delay(360L)
            while (isPressed) {
                currentOnTrigger()
                haptic.triggerIfEnabled(hapticsEnabled)
                delay(140L)
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (isPressed) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else Color.Transparent
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        haptic.triggerIfEnabled(hapticsEnabled)
                        currentOnTrigger()
                        tryAwaitRelease()
                        isPressed = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isPressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
fun TouchpadControl(
    hapticsEnabled: Boolean,
    onMouseMove: (dx: Int, dy: Int) -> Unit,
    onMouseClick: () -> Unit,
    onKey: (SamsungKey) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val currentMove by rememberUpdatedState(onMouseMove)
    val currentClick by rememberUpdatedState(onMouseClick)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 160.dp else 236.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var accumX = 0f
                        var accumY = 0f
                        detectDragGestures(
                            onDragStart = {
                                accumX = 0f
                                accumY = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                accumX += dragAmount.x * 1.35f
                                accumY += dragAmount.y * 1.35f
                                val dx = accumX.roundToInt()
                                val dy = accumY.roundToInt()
                                if (dx != 0 || dy != 0) {
                                    accumX -= dx
                                    accumY -= dy
                                    currentMove(dx, dy)
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                haptic.triggerIfEnabled(hapticsEnabled)
                                currentClick()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier.size(if (compact) 30.dp else 36.dp)
                    )
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.drag_touchpad_hint),
                        style = if (compact) {
                            MaterialTheme.typography.bodySmall
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.touchpad_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SecondaryActionButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = stringResource(com.example.freetvremote.R.string.back),
                hapticsEnabled = hapticsEnabled,
                onClick = { onKey(SamsungKey.BACK) },
                modifier = Modifier.weight(1f),
                height = if (compact) 42.dp else 46.dp
            )
            SecondaryActionButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardReturn,
                label = stringResource(com.example.freetvremote.R.string.select),
                hapticsEnabled = hapticsEnabled,
                onClick = { onKey(SamsungKey.ENTER) },
                modifier = Modifier.weight(1f),
                height = if (compact) 42.dp else 46.dp
            )
            SecondaryActionButton(
                icon = Icons.Rounded.Close,
                label = stringResource(com.example.freetvremote.R.string.exit),
                hapticsEnabled = hapticsEnabled,
                onClick = { onKey(SamsungKey.EXIT) },
                modifier = Modifier.weight(1f),
                height = if (compact) 42.dp else 46.dp
            )
        }
    }
}

@Composable
fun NumpadControl(
    hapticsEnabled: Boolean,
    onKey: (SamsungKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val rows = listOf(
        listOf("1" to SamsungKey.NUM_1, "2" to SamsungKey.NUM_2, "3" to SamsungKey.NUM_3),
        listOf("4" to SamsungKey.NUM_4, "5" to SamsungKey.NUM_5, "6" to SamsungKey.NUM_6),
        listOf("7" to SamsungKey.NUM_7, "8" to SamsungKey.NUM_8, "9" to SamsungKey.NUM_9)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { (digit, key) ->
                    Surface(
                        onClick = {
                            haptic.triggerIfEnabled(hapticsEnabled)
                            onKey(key)
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Bottom row: Pre-Ch, 0, Ch List
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = {
                    haptic.triggerIfEnabled(hapticsEnabled)
                    onKey(SamsungKey.PRE_CH)
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "PRE-CH",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                onClick = {
                    haptic.triggerIfEnabled(hapticsEnabled)
                    onKey(SamsungKey.NUM_0)
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                onClick = {
                    haptic.triggerIfEnabled(hapticsEnabled)
                    onKey(SamsungKey.CH_LIST)
                },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "CH LIST",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Samsung A/B/C/D color buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple("A", TvColorRed, SamsungKey.RED),
                Triple("B", TvColorGreen, SamsungKey.GREEN),
                Triple("C", TvColorYellow, SamsungKey.YELLOW),
                Triple("D", TvColorBlue, SamsungKey.BLUE)
            ).forEach { (label, color, key) ->
                Surface(
                    onClick = {
                        haptic.triggerIfEnabled(hapticsEnabled)
                        onKey(key)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = color.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VolumeChannelSection(
    hapticsEnabled: Boolean,
    onKey: (SamsungKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Volume Rocker
        RockerControl(
            title = "VOL",
            topIcon = Icons.Rounded.Add,
            topDesc = "Volume Up",
            bottomIcon = Icons.Rounded.Remove,
            bottomDesc = "Volume Down",
            hapticsEnabled = hapticsEnabled,
            onTop = { onKey(SamsungKey.VOL_UP) },
            onBottom = { onKey(SamsungKey.VOL_DOWN) },
            modifier = Modifier.weight(1f)
        )

        // Center column: Mute & Subtitle / Ch List
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                onClick = {
                    haptic.triggerIfEnabled(hapticsEnabled)
                    onKey(SamsungKey.MUTE)
                },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(com.example.freetvremote.R.string.mute),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.mute),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                onClick = {
                    haptic.triggerIfEnabled(hapticsEnabled)
                    onKey(SamsungKey.CH_LIST)
                },
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.List,
                        contentDescription = stringResource(com.example.freetvremote.R.string.channel_list),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.channel_list_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Channel Rocker
        RockerControl(
            title = "CH",
            topIcon = Icons.Rounded.KeyboardArrowUp,
            topDesc = "Channel Up",
            bottomIcon = Icons.Rounded.KeyboardArrowDown,
            bottomDesc = "Channel Down",
            hapticsEnabled = hapticsEnabled,
            onTop = { onKey(SamsungKey.CH_UP) },
            onBottom = { onKey(SamsungKey.CH_DOWN) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RockerControl(
    title: String,
    topIcon: ImageVector,
    topDesc: String,
    bottomIcon: ImageVector,
    bottomDesc: String,
    hapticsEnabled: Boolean,
    onTop: () -> Unit,
    onBottom: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(134.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            RepeatableIconPad(
                icon = topIcon,
                contentDescription = topDesc,
                hapticsEnabled = hapticsEnabled,
                onTrigger = onTop,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            RepeatableIconPad(
                icon = bottomIcon,
                contentDescription = bottomDesc,
                hapticsEnabled = hapticsEnabled,
                onTrigger = onBottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
fun MediaPlaybackStrip(
    hapticsEnabled: Boolean,
    onKey: (SamsungKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val items = listOf(
                Triple(Icons.Rounded.FastRewind, stringResource(com.example.freetvremote.R.string.rewind), SamsungKey.REWIND),
                Triple(Icons.Rounded.PlayArrow, stringResource(com.example.freetvremote.R.string.play), SamsungKey.PLAY),
                Triple(Icons.Rounded.Pause, stringResource(com.example.freetvremote.R.string.pause), SamsungKey.PAUSE),
                Triple(Icons.Rounded.Stop, stringResource(com.example.freetvremote.R.string.stop), SamsungKey.STOP),
                Triple(Icons.Rounded.FastForward, stringResource(com.example.freetvremote.R.string.fast_forward), SamsungKey.FAST_FORWARD),
                Triple(Icons.Rounded.ClosedCaption, stringResource(com.example.freetvremote.R.string.subtitles), SamsungKey.SUBTITLE)
            )

            items.forEach { (icon, desc, key) ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptic.triggerIfEnabled(hapticsEnabled)
                            onKey(key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = desc,
                        tint = if (key == SamsungKey.PLAY) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryActionButton(
    icon: ImageVector,
    label: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp
) {
    val haptic = LocalHapticFeedback.current
    FilledTonalButton(
        onClick = {
            haptic.triggerIfEnabled(hapticsEnabled)
            onClick()
        },
        modifier = modifier.height(height),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TvTextInputDialog(
    onDismiss: () -> Unit,
    onSendText: (text: String, finishInput: Boolean) -> Unit,
    onSendKey: (SamsungKey) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(com.example.freetvremote.R.string.send_text_to_tv)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(com.example.freetvremote.R.string.send_text_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(com.example.freetvremote.R.string.text_or_search)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (text.isNotBlank()) {
                                onSendText(text, true)
                                text = ""
                                onDismiss()
                            }
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSendKey(SamsungKey.BACK) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(stringResource(com.example.freetvremote.R.string.tv_back), style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onSendKey(SamsungKey.ENTER) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(stringResource(com.example.freetvremote.R.string.tv_enter), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = {
                    onSendText(text, true)
                    text = ""
                    onDismiss()
                }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(com.example.freetvremote.R.string.send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(com.example.freetvremote.R.string.close))
            }
        }
    )
}

@Composable
fun LocalNetworkPermissionCard(
    onGrantPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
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
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.local_network_permission_needed),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = stringResource(com.example.freetvremote.R.string.local_network_permission_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                    )
                }
            }
            Button(
                onClick = onGrantPermission,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(com.example.freetvremote.R.string.allow_local_network))
            }
        }
    }
}
