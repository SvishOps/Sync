/*
 * SPDX-FileCopyrightText: 2024 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SyncLightColorScheme = lightColorScheme(
    primary = Color(0xFF2E9B77),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDEEE7),
    onPrimaryContainer = Color(0xFF0E3F2F),
    secondary = Color(0xFF262421),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5DFD2),
    onSecondaryContainer = Color(0xFF262421),
    background = Color(0xFFECE7DD),
    onBackground = Color(0xFF262421),
    surface = Color(0xFFF7F4EC),
    onSurface = Color(0xFF262421),
    surfaceVariant = Color(0xFFE5DFD2),
    onSurfaceVariant = Color(0xFF6A665E),
    surfaceContainerLow = Color(0xFFF3EFE6),
    surfaceContainer = Color(0xFFF7F4EC),
    surfaceContainerHigh = Color(0xFFEBE6DA),
    outline = Color(0xFFD9D3C5),
    outlineVariant = Color(0xFFE3DDD0),
)

private val SyncDarkColorScheme = darkColorScheme(
    primary = Color(0xFF3EC499),
    onPrimary = Color(0xFF07251B),
    primaryContainer = Color(0xFF133429),
    onPrimaryContainer = Color(0xFFC8F5E4),
    secondary = Color(0xFFF5F3EE),
    onSecondary = Color(0xFF161618),
    secondaryContainer = Color(0xFF2E2E32),
    onSecondaryContainer = Color(0xFFF5F3EE),
    background = Color(0xFF161618),
    onBackground = Color(0xFFF5F3EE),
    surface = Color(0xFF242427),
    onSurface = Color(0xFFF5F3EE),
    surfaceVariant = Color(0xFF2E2E32),
    onSurfaceVariant = Color(0xFF9E9B95),
    surfaceContainerLow = Color(0xFF1C1C1F),
    surfaceContainer = Color(0xFF242427),
    surfaceContainerHigh = Color(0xFF2B2B2F),
    outline = Color(0xFF38383C),
    outlineVariant = Color(0xFF2D2D31),
)

private val SyncShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val SyncTypography = Typography(
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun KdeTheme(context: Context, content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) SyncDarkColorScheme else SyncLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = SyncShapes,
        typography = SyncTypography,
        content = content,
    )
}
