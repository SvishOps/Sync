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
    onWifiSettingsClick: () -> Unit = {},
    onNotificationSettingsClick: () -> Unit = {},
    onLocalNetworkPermissionClick: () -> Unit = {},
    onScanQrClick: () -> Unit = {},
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
        onWifiSettingsClick = onWifiSettingsClick,
        onNotificationSettingsClick = onNotificationSettingsClick,
        onLocalNetworkPermissionClick = onLocalNetworkPermissionClick,
        onScanQrClick = onScanQrClick,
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
    onWifiSettingsClick: () -> Unit,
    onNotificationSettingsClick: () -> Unit,
    onLocalNetworkPermissionClick: () -> Unit,
    onScanQrClick: () -> Unit = {},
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
                            CardContent(
                                device = connectedDevice,
                                onClick = onClick
                            )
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

            // Material 3 Bottom Pill Navigation Bar
            SyncBottomPillBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                bottomInset = bottomInset,
                selectedIndex = selectedTab,
                onSelect = { idx ->
                    when (idx) {
                        0 -> selectedTab = 0
                        1 -> {
                            selectedTab = 0
                            onScanQrClick()
                        }
                        2 -> {
                            selectedTab = 2
                            onRefresh()
                        }
                        3 -> {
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
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "domePulse"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .clip(RoundedCornerShape(28.dp))
        ) {
            val containerWidth = maxWidth
            val containerHeight = maxHeight

            // Large multi-ring radar beam anchored at bottom center
            val domeCenterX = containerWidth / 2
            val domeCenterY = containerHeight + 24.dp
            val maxRadius = (containerHeight - 8.dp).coerceAtLeast(320.dp)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = domeCenterX.toPx()
                val cy = domeCenterY.toPx()
                val maxR = maxRadius.toPx()

                // Layered translucent radar beam zones
                val ringFactors = listOf(1.00f, 0.83f, 0.66f, 0.50f, 0.34f)
                ringFactors.forEachIndexed { idx, factor ->
                    val r = maxR * factor
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryContainer.copy(alpha = 0.22f + idx * 0.08f),
                                primaryContainer.copy(alpha = 0.12f + idx * 0.05f),
                                primaryContainer.copy(alpha = 0.04f)
                            ),
                            center = Offset(cx, cy - r * 0.3f),
                            radius = r * 1.1f
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.10f + idx * 0.03f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }

                // 4 staggered expanding radar beam waves radiating from the center beam icon
                val originY = (containerHeight - 88.dp).toPx()
                listOf(0f, 0.25f, 0.50f, 0.75f).forEach { phaseOffset ->
                    val p = (pulse + phaseOffset) % 1f
                    val waveRadius = 26.dp.toPx() + p * (maxR * 0.88f)
                    drawCircle(
                        color = primaryColor.copy(alpha = (1f - p) * 0.26f),
                        radius = waveRadius,
                        center = Offset(cx, originY),
                        style = Stroke(width = (2.2f - p * 1.0f).dp.toPx())
                    )
                }
            }

            // Status chip at top-right
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp),
                shape = RoundedCornerShape(50),
                color = primaryContainer.copy(alpha = 0.92f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (connected.isNotEmpty()) primaryColor else Color(0xFFE5A93C))
                    )
                    Text(
                        text = when {
                            isRefreshing -> "Scanning…"
                            connected.isNotEmpty() -> "${connected.size} Connected"
                            available.isNotEmpty() -> "${available.size} In Range"
                            else -> "Radar Active"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Smaller device bubbles popping up inside the radar beam rings
            val bubbleSize = 46.dp
            val bubbleBoxWidth = 84.dp
            val maxHorizontalOffset = (containerWidth / 2) - (bubbleBoxWidth / 2) - 8.dp
            // (angleDeg, radiusFactor) coordinates placed inside the concentric radar rings
            val radarSlots: List<Pair<Double, Float>> = when (allNearby.size) {
                0 -> listOf(-62.0 to 0.66f)
                1 -> listOf(-122.0 to 0.66f, -58.0 to 0.66f)
                2 -> listOf(-124.0 to 0.68f, -84.0 to 0.82f, -54.0 to 0.65f)
                3 -> listOf(-130.0 to 0.72f, -94.0 to 0.84f, -60.0 to 0.64f, -44.0 to 0.83f)
                4 -> listOf(-136.0 to 0.76f, -106.0 to 0.84f, -74.0 to 0.82f, -54.0 to 0.62f, -122.0 to 0.58f)
                else -> listOf(-136.0 to 0.78f, -106.0 to 0.85f, -74.0 to 0.83f, -52.0 to 0.64f, -124.0 to 0.60f, -42.0 to 0.82f)
            }

            allNearby.forEachIndexed { idx, device ->
                val (angleDeg, radiusFactor) = radarSlots[idx]
                val angleRad = angleDeg * PI / 180.0
                val ringR = maxRadius * radiusFactor
                val rawDx = ringR * cos(angleRad).toFloat()
                val clampedDx = rawDx.coerceIn(-maxHorizontalOffset, maxHorizontalOffset)
                val bx: Dp = domeCenterX + clampedDx - (bubbleBoxWidth / 2)
                val by: Dp = domeCenterY + (ringR * sin(angleRad).toFloat()) - (bubbleSize / 2)
                FloatingArcDeviceBubble(
                    modifier = Modifier.offset(x = bx, y = by),
                    device = device,
                    bubbleSize = bubbleSize,
                    boxWidth = bubbleBoxWidth,
                    onClick = { onDeviceClick(device.id) }
                )
            }

            // Compact "+" Pair QR bubble inside the radar range
            val (addAngleDeg, addRadiusFactor) = radarSlots.last()
            val addAngleRad = addAngleDeg * PI / 180.0
            val addRingR = maxRadius * addRadiusFactor
            val addDx = (addRingR * cos(addAngleRad).toFloat()).coerceIn(-maxHorizontalOffset, maxHorizontalOffset)
            val addX: Dp = domeCenterX + addDx - (bubbleBoxWidth / 2)
            val addY: Dp = domeCenterY + (addRingR * sin(addAngleRad).toFloat()) - (bubbleSize / 2)
            FloatingArcAddBubble(
                modifier = Modifier.offset(x = addX, y = addY),
                bubbleSize = bubbleSize,
                boxWidth = bubbleBoxWidth,
                onClick = onAddPairClick
            )

            // Centered emerald beam/radar icon + title + subtitle anchored inside inner core
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nearby_beam_24dp),
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sync Beam",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (allNearby.isEmpty()) {
                        "Scanning nearby Wi-Fi & Bluetooth • Tap + to pair"
                    } else {
                        "Tap any device in radar range to beam"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2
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
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Surface(
                modifier = Modifier.size(bubbleSize),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 6.dp,
                border = BorderStroke(
                    width = 1.8.dp,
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
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(ringColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = device.name,
            style = MaterialTheme.typography.labelSmall,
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
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(bubbleSize),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = 6.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = "Pair QR",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Pair QR",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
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
    onSelect: (Int) -> Unit
) {
    val tabs = remember {
        listOf(
            BottomPillTab("Beam", R.drawable.ic_nearby_beam_24dp),
            BottomPillTab("Pair QR", R.drawable.ic_qr_code_scanner_24dp),
            BottomPillTab("Scan", R.drawable.ic_action_refresh_24dp),
            BottomPillTab("Settings", R.drawable.ic_settings_24dp)
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp
    ) {
        Column {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .padding(bottom = bottomInset),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelect(index) }
                            )
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = tab.iconRes),
                                contentDescription = tab.label,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
