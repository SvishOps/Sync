/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.pairing

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.kde.kdeconnect.extensions.safeDrawingBottomPadding
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.components.KdeThemePreviews
import org.kde.kdeconnect.ui.compose.components.SectionHeader
import org.kde.kdeconnect.ui.compose.model.device.DeviceUiModel
import org.kde.kdeconnect_tp.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PairingScreen(
    uiState: PairingUiState,
    onClick: (String) -> Unit,
    onQuickAction: (deviceId: String, action: String) -> Unit = { _, _ -> },
    onWifiSettingsClick: () -> Unit = {},
    onNotificationSettingsClick: () -> Unit = {},
    onLocalNetworkPermissionClick: () -> Unit = {},
    onScanQrClick: () -> Unit = {},
    onBluetoothSettingsClick: () -> Unit = {},
    onBatterySettingsClick: () -> Unit = {},
    onProtocolModeChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onSettingsClick: () -> Unit = {}
) {
    val lazyListState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()

    PairingScreenContent(
        lazyListState = lazyListState,
        pullRefreshState = pullRefreshState,
        uiState = uiState,
        onClick = onClick,
        onQuickAction = onQuickAction,
        onWifiSettingsClick = onWifiSettingsClick,
        onNotificationSettingsClick = onNotificationSettingsClick,
        onLocalNetworkPermissionClick = onLocalNetworkPermissionClick,
        onScanQrClick = onScanQrClick,
        onBluetoothSettingsClick = onBluetoothSettingsClick,
        onBatterySettingsClick = onBatterySettingsClick,
        onProtocolModeChange = onProtocolModeChange,
        onRefresh = onRefresh,
        onSettingsClick = onSettingsClick
    )
}

@Composable
private fun PairingScreenContent(
    lazyListState: LazyListState,
    pullRefreshState: PullToRefreshState,
    uiState: PairingUiState,
    onClick: (String) -> Unit,
    onQuickAction: (deviceId: String, action: String) -> Unit = { _, _ -> },
    onWifiSettingsClick: () -> Unit,
    onNotificationSettingsClick: () -> Unit,
    onLocalNetworkPermissionClick: () -> Unit,
    onScanQrClick: () -> Unit = {},
    onBluetoothSettingsClick: () -> Unit = {},
    onBatterySettingsClick: () -> Unit = {},
    onProtocolModeChange: (String) -> Unit = {},
    onRefresh: () -> Unit = {},
    onSettingsClick: () -> Unit = {}
) {
    val bottomInset = safeDrawingBottomPadding().calculateBottomPadding()
    var selectedTab by remember { mutableIntStateOf(0) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                state = pullRefreshState
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomInset + 96.dp
                    ),
                    state = lazyListState
                ) {
                    item {
                        AirDropBeamDomeHero(
                            connected = uiState.connected,
                            available = uiState.available,
                            isRefreshing = uiState.isRefreshing,
                            onDeviceClick = onClick,
                            onAddPairClick = onScanQrClick
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Permission & network status banners
                    item {
                        PairingExplanations(
                            uiState = uiState,
                            onWifiSettingsClick = onWifiSettingsClick,
                            onNotificationSettingsClick = onNotificationSettingsClick,
                            onLocalNetworkPermissionClick = onLocalNetworkPermissionClick
                        )
                    }

                    // Connected devices
                    item {
                        SectionHeader(title = stringResource(id = R.string.category_connected_devices))
                    }
                    if (uiState.connected.isEmpty()) {
                        item {
                            EmptyPlaceholder()
                        }
                    } else {
                        itemsIndexed(
                            items = uiState.connected,
                            key = { _, connectedDevice -> connectedDevice.id }
                        ) { _, connectedDevice ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                CardContent(
                                    device = connectedDevice,
                                    onClick = onClick
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                ConnectedDeviceShortcutPill(
                                    deviceId = connectedDevice.id,
                                    onQuickAction = onQuickAction
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }
                    }

                    // Available devices
                    if (uiState.available.isNotEmpty()) {
                        item {
                            SectionHeader(title = stringResource(id = R.string.category_not_paired_devices))
                        }
                        itemsIndexed(
                            items = uiState.available,
                            key = { _, availableDevice -> availableDevice.id }
                        ) { _, availableDevice ->
                            CardContent(
                                device = availableDevice,
                                onClick = onClick
                            )
                        }
                    }

                    // Remembered devices
                    if (uiState.remembered.isNotEmpty()) {
                        item {
                            SectionHeader(title = stringResource(id = R.string.category_remembered_devices))
                        }
                        itemsIndexed(
                            items = uiState.remembered,
                            key = { _, rememberedDevice -> rememberedDevice.id }
                        ) { _, rememberedDevice ->
                            CardContent(
                                device = rememberedDevice,
                                onClick = onClick
                            )
                        }
                    }
                }
            }

            // Material 3 Bottom Pill Navigation Bar (Protocol Switcher + Pair QR + Settings)
            SyncBottomPillBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                bottomInset = bottomInset,
                selectedIndex = selectedTab,
                protocolMode = uiState.protocolMode,
                isBluetoothEnabled = uiState.isBluetoothEnabled,
                isIgnoringBatteryOptimizations = uiState.isIgnoringBatteryOptimizations,
                onProtocolModeChange = onProtocolModeChange,
                onBluetoothSettingsClick = onBluetoothSettingsClick,
                onBatterySettingsClick = onBatterySettingsClick,
                onSelect = { idx ->
                    when (idx) {
                        1 -> {
                            selectedTab = 0
                            onScanQrClick()
                        }
                        2 -> {
                            selectedTab = 0
                            onSettingsClick()
                        }
                    }
                }
            )
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun AirDropBeamDomeHero(
    connected: List<DeviceUiModel>,
    available: List<DeviceUiModel>,
    isRefreshing: Boolean,
    onDeviceClick: (String) -> Unit,
    onAddPairClick: () -> Unit
) {
    val allNearby = (connected + available).take(5)
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val surfaceColor = MaterialTheme.colorScheme.surface
    val infiniteTransition = rememberInfiniteTransition(label = "beamDome")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "domePulse"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(RoundedCornerShape(24.dp))
        ) {
            val containerWidth = maxWidth
            val containerHeight = maxHeight

            // Compact SHAREit-style radar occupying only the top ~1/3 of the screen
            val domeCenterX = containerWidth / 2
            val domeCenterY = containerHeight - 36.dp
            val maxRadius = minOf(containerWidth * 0.48f, containerHeight - 44.dp)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = domeCenterX.toPx()
                val cy = domeCenterY.toPx()
                val maxR = maxRadius.toPx()

                // 4 intense staggered dynamic radar beam waves (no static rings)
                listOf(0f, 0.25f, 0.50f, 0.75f).forEach { phaseOffset ->
                    val p = (pulse + phaseOffset) % 1f
                    val waveRadius = 16.dp.toPx() + p * (maxR * 0.96f)
                    val fade = (1f - p)
                    // Soft wide emerald glow halo
                    drawCircle(
                        color = primaryColor.copy(alpha = fade * 0.22f),
                        radius = waveRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = (10.dp - (4.dp * p)).toPx())
                    )
                    // Bright crisp dynamic beam core
                    drawCircle(
                        color = primaryColor.copy(alpha = fade * 0.78f),
                        radius = waveRadius,
                        center = Offset(cx, cy),
                        style = Stroke(width = (3.2.dp - (1.6.dp * p)).toPx())
                    )
                }
            }

            // Compact status chip at top-right
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(50),
                color = primaryContainer.copy(alpha = 0.92f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (connected.isNotEmpty()) primaryColor else Color(0xFFE5A93C))
                    )
                    Text(
                        text = when {
                            isRefreshing -> "Scanning…"
                            connected.isNotEmpty() -> "${connected.size} Nearby"
                            available.isNotEmpty() -> "${available.size} Found"
                            else -> "Radar On"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Small SHAREit-style device bubbles popping up inside the radar range
            val bubbleSize = 36.dp
            val bubbleBoxWidth = 72.dp
            val maxHorizontalOffset = (containerWidth / 2) - (bubbleBoxWidth / 2) - 8.dp
            val radarSlots: List<Pair<Double, Float>> = when (allNearby.size) {
                0 -> listOf(-32.0 to 0.72f)
                1 -> listOf(-142.0 to 0.74f, -34.0 to 0.72f)
                2 -> listOf(-144.0 to 0.76f, -94.0 to 0.80f, -32.0 to 0.72f)
                3 -> listOf(-148.0 to 0.78f, -108.0 to 0.82f, -52.0 to 0.74f, -24.0 to 0.86f)
                4 -> listOf(-150.0 to 0.80f, -118.0 to 0.72f, -84.0 to 0.84f, -44.0 to 0.74f, -22.0 to 0.88f)
                else -> listOf(-152.0 to 0.82f, -122.0 to 0.72f, -92.0 to 0.84f, -58.0 to 0.76f, -28.0 to 0.84f, -142.0 to 0.56f)
            }

            allNearby.forEachIndexed { idx, device ->
                val (angleDeg, radiusFactor) = radarSlots[idx]
                val angleRad = angleDeg * PI / 180.0
                val ringR = maxRadius * radiusFactor
                val clampedDx = (ringR * cos(angleRad).toFloat()).coerceIn(-maxHorizontalOffset, maxHorizontalOffset)
                val bx: Dp = domeCenterX + clampedDx - (bubbleBoxWidth / 2)
                val by: Dp = (domeCenterY + (ringR * sin(angleRad).toFloat()) - (bubbleSize / 2)).coerceAtLeast(10.dp)
                FloatingArcDeviceBubble(
                    modifier = Modifier.offset(x = bx, y = by),
                    device = device,
                    bubbleSize = bubbleSize,
                    boxWidth = bubbleBoxWidth,
                    onClick = { onDeviceClick(device.id) }
                )
            }

            // Compact centered radar icon + label at bottom core
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nearby_beam_24dp),
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Sync Beam",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun FloatingArcDeviceBubble(
    modifier: Modifier = Modifier,
    device: DeviceUiModel,
    bubbleSize: Dp,
    boxWidth: Dp,
    onClick: () -> Unit
) {
    var poppedIn by remember(device.id) { mutableStateOf(false) }
    LaunchedEffect(device.id) { poppedIn = true }
    val popScale by animateFloatAsState(
        targetValue = if (poppedIn) 1f else 0.35f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bubblePop"
    )

    val ringColor = when {
        device.isPaired && device.isReachable -> MaterialTheme.colorScheme.primary
        device.isReachable -> Color(0xFFE5A93C)
        else -> MaterialTheme.colorScheme.outline
    }

    Column(
        modifier = modifier
            .width(boxWidth)
            .scale(popScale)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                modifier = Modifier.size(bubbleSize),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 4.dp,
                border = BorderStroke(
                    width = 1.5.dp,
                    color = if (device.isPaired && device.isReachable) ringColor else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (device.icon > 0) {
                        Image(
                            imageVector = ImageVector.vectorResource(id = device.icon),
                            contentDescription = device.name,
                            colorFilter = ColorFilter.tint(
                                if (device.isPaired && device.isReachable) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(1.8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(ringColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = device.name,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FloatingArcAddBubble(
    modifier: Modifier = Modifier,
    bubbleSize: Dp,
    boxWidth: Dp,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .width(boxWidth)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(bubbleSize),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = 4.dp,
            border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = "Pair QR",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Pair QR",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ConnectedDeviceShortcutPill(
    deviceId: String,
    onQuickAction: (deviceId: String, action: String) -> Unit
) {
    val actions = remember {
        listOf(
            Triple("files", "Files", R.drawable.ic_send_file_24dp),
            Triple("clipboard", "Clipboard", R.drawable.ic_baseline_content_paste_24),
            Triple("mirror", "Mirror", R.drawable.ic_presenter_24dp),
            Triple("ping", "Ping", R.drawable.ic_ring_device_24dp)
        )
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            actions.forEach { (key, label, iconRes) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onQuickAction(deviceId, key) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = label,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class BottomPillTab(
    val label: String,
    @DrawableRes val iconRes: Int
)

@Composable
private fun SyncBottomPillBar(
    modifier: Modifier = Modifier,
    bottomInset: Dp,
    selectedIndex: Int,
    protocolMode: String = "auto",
    isBluetoothEnabled: Boolean = true,
    isIgnoringBatteryOptimizations: Boolean = true,
    onProtocolModeChange: (String) -> Unit = {},
    onBluetoothSettingsClick: () -> Unit = {},
    onBatterySettingsClick: () -> Unit = {},
    onSelect: (Int) -> Unit
) {
    val needsBatteryFix = !isIgnoringBatteryOptimizations
    val needsBtOffWarning = protocolMode != "lan" && !isBluetoothEnabled
    var protocolMenuExpanded by remember { mutableStateOf(false) }

    val protocolLabel = when (protocolMode) {
        "bt" -> "Bluetooth"
        "lan" -> "LAN / Wi-Fi"
        else -> "Auto"
    }
    val tabs = remember(protocolLabel) {
        listOf(
            BottomPillTab(protocolLabel, R.drawable.ic_nearby_beam_24dp),
            BottomPillTab("Pair QR", R.drawable.ic_qr_code_scanner_24dp),
            BottomPillTab("Settings", R.drawable.ic_settings_24dp)
        )
    }

    // Floating Material 3 Capsule Pill Bar with attached elevated central circular action button
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = bottomInset + 14.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Attached rounded capsule bar behind/below the central circle
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            shape = RoundedCornerShape(31.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left tab: Protocol switcher popup (Auto / Bluetooth / LAN)
                val leftTab = tabs[0]
                val leftInteraction = remember { MutableInteractionSource() }
                val leftAccent = when {
                    needsBatteryFix -> Color(0xFFFF6B6B)
                    needsBtOffWarning -> Color(0xFFE5A93C)
                    else -> MaterialTheme.colorScheme.primary
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (needsBatteryFix) Color(0x28FF6B6B)
                            else if (needsBtOffWarning) Color(0x28E5A93C)
                            else MaterialTheme.colorScheme.primaryContainer
                        )
                        .clickable(
                            interactionSource = leftInteraction,
                            indication = null,
                            onClick = { protocolMenuExpanded = true }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(leftAccent)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = leftTab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = leftAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    DropdownMenu(
                        expanded = protocolMenuExpanded,
                        onDismissRequest = { protocolMenuExpanded = false }
                    ) {
                        listOf(
                            "auto" to "Auto (LAN > BT)",
                            "bt" to "Bluetooth Only",
                            "lan" to "LAN / Wi-Fi Only"
                        ).forEach { (mode, label) ->
                            val isActive = protocolMode == mode
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isActive) "✓  $label" else "     $label",
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    protocolMenuExpanded = false
                                    onProtocolModeChange(mode)
                                }
                            )
                        }
                        if (needsBatteryFix || needsBtOffWarning) {
                            HorizontalDivider()
                        }
                        if (needsBatteryFix) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Fix Battery Optimization",
                                        color = Color(0xFFFF6B6B),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                onClick = {
                                    protocolMenuExpanded = false
                                    onBatterySettingsClick()
                                }
                            )
                        }
                        if (needsBtOffWarning) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Turn On Bluetooth",
                                        color = Color(0xFFE5A93C),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                onClick = {
                                    protocolMenuExpanded = false
                                    onBluetoothSettingsClick()
                                }
                            )
                        }
                    }
                }

                // Spacer reserving room for the central circular button
                Spacer(modifier = Modifier.width(80.dp))

                // Right tab: Plugin Settings
                val rightTab = tabs[2]
                val rightSelected = selectedIndex == 2
                val rightInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            if (rightSelected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable(
                            interactionSource = rightInteraction,
                            indication = null,
                            onClick = { onSelect(2) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = rightTab.iconRes),
                            contentDescription = rightTab.label,
                            tint = if (rightSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = rightTab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (rightSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (rightSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Attached central circular button (Pair QR) nestled directly into the pill bar
        val centerTab = tabs[1]
        val centerInteraction = remember { MutableInteractionSource() }
        Surface(
            modifier = Modifier
                .size(72.dp)
                .clickable(
                    interactionSource = centerInteraction,
                    indication = null,
                    onClick = { onSelect(1) }
                ),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(3.dp, MaterialTheme.colorScheme.background),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = centerTab.iconRes),
                    contentDescription = centerTab.label,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = centerTab.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PairingExplanations(
    uiState: PairingUiState,
    onWifiSettingsClick: () -> Unit,
    onNotificationSettingsClick: () -> Unit,
    onLocalNetworkPermissionClick: () -> Unit
) {
    Column {
        if (!uiState.hasLocalNetworkPermission) {
            PairingExplanationRow(
                text = stringResource(id = R.string.pairing_missing_local_network_permission),
                icon = R.drawable.ic_warning,
                isWarning = true,
                onClick = onLocalNetworkPermissionClick
            )
        }

        if (!uiState.hasNotificationsPermission) {
            PairingExplanationRow(
                text = stringResource(R.string.no_notifications),
                icon = R.drawable.ic_warning,
                isWarning = true,
                onClick = onNotificationSettingsClick
            )
        }

        if (!uiState.hasLocalNetworkPermission || !uiState.hasNotificationsPermission) {
            return
        }

        if (uiState.hasDuplicateNames) {
            DuplicateNamesWarning()
        }

        val someDevicesReachable = uiState.available.isNotEmpty() || uiState.connected.isNotEmpty()

        if (someDevicesReachable || uiState.isWifiAvailable) {
            if (!uiState.isTrustedNetwork) {
                PairingExplanationRow(
                    text = stringResource(R.string.on_non_trusted_message),
                    icon = R.drawable.ic_warning,
                    isWarning = true
                )
            }
        } else {
            PairingExplanationRow(
                text = stringResource(R.string.no_wifi),
                icon = R.drawable.ic_wifi,
                isWarning = true,
                onClick = onWifiSettingsClick
            )
        }
    }
}

@Composable
fun PairingExplanationRow(
    text: String,
    icon: Int? = null,
    isWarning: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val badgeBg = if (isWarning) Color(0xFFF4B41A).copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer
    val iconTint = if (isWarning) Color(0xFFD98200) else MaterialTheme.colorScheme.primary

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isWarning) Color(0xFFF4B41A).copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        onClick = { onClick?.invoke() },
        enabled = onClick != null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = icon),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(color = iconTint),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onClick != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    painter = painterResource(id = R.drawable.outline_arrow_right_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun DuplicateNamesWarning() {
    PairingExplanationRow(
        text = stringResource(id = R.string.pairing_duplicate_names),
        icon = R.drawable.ic_warning,
        isWarning = true
    )
}

@Composable
fun EmptyPlaceholder() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_wifi),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(color = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "No Devices Connected",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Open Sync on your computer on the same Wi-Fi network, or tap Pair QR on the arc above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CardContent(
    device: DeviceUiModel,
    onClick: (String) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = { onClick(device.id) }
    ) {
        PairingScreenCardContent(device = device)
    }
}

@Composable
private fun PairingScreenCardContent(device: DeviceUiModel) {
    val statusColor = when {
        device.isReachable && device.isPaired -> Color(0xFF22C55E)
        device.isReachable -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF8E8E93)
    }
    val statusLabel = when {
        device.isReachable && device.isPaired -> "Connected"
        device.isReachable -> "Available to pair"
        else -> "Offline"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (device.icon > 0) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        if (device.isReachable) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    imageVector = ImageVector.vectorResource(id = device.icon),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(
                        color = if (device.isReachable) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            if (device.summaryRes > 0) {
                Text(
                    text = stringResource(id = device.summaryRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE53935),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Icon(
            painter = painterResource(id = R.drawable.outline_arrow_right_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@KdeThemePreviews
@Composable
private fun PreviewCompose() {
    KdeTheme(context = LocalContext.current) {
        val lazyListState = rememberLazyListState()
        val pullRefreshState = rememberPullToRefreshState()

        PairingScreenContent(
            lazyListState = lazyListState,
            pullRefreshState = pullRefreshState,
            uiState = PairingUiState(
                isWifiAvailable = true,
                hasNotificationsPermission = true,
                hasLocalNetworkPermission = true,
                isTrustedNetwork = true,
                hasDuplicateNames = false,
                connected = listOf(
                    DeviceUiModel(
                        id = "_2504584b_6aa2_3cd6_bd1b_5e958aa6cd21_",
                        icon = R.drawable.ic_device_desktop_32dp,
                        name = "DESKTOP-SvishOps",
                        summaryRes = 0,
                        isReachable = true,
                        isPaired = true
                    )
                ),
                available = listOf(
                    DeviceUiModel(
                        id = "_2504584b_6aa2_3cd6_bd1b_5e958aa6cd23_",
                        icon = R.drawable.ic_device_laptop_32dp,
                        name = "Work Laptop",
                        summaryRes = 0,
                        isReachable = true,
                        isPaired = false
                    )
                ),
                remembered = emptyList(),
                isRefreshing = false
            ),
            onClick = { /* Do nothing */ },
            onWifiSettingsClick = { /* Do nothing */ },
            onNotificationSettingsClick = { /* Do nothing */ },
            onLocalNetworkPermissionClick = { /* Do nothing */ },
            onRefresh = { /* Do nothing */ }
        )
    }
}
