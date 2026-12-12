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
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8F2FF),
    onPrimaryContainer = Color(0xFF003B7A),
    secondary = Color(0xFF34B28A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2F7F0),
    onSecondaryContainer = Color(0xFF0C4736),
    background = Color(0xFFF4F5F7),
    onBackground = Color(0xFF14171F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14171F),
    surfaceVariant = Color(0xFFE9ECF2),
    onSurfaceVariant = Color(0xFF5C6370),
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F2F5),
    outline = Color(0xFFE2E5EC),
    outlineVariant = Color(0xFFEBEEF3),
)

private val SyncDarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B9BFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A2A4D),
    onPrimaryContainer = Color(0xFFD6EAFF),
    secondary = Color(0xFF3EC499),
    onSecondary = Color(0xFF062E22),
    secondaryContainer = Color(0xFF12382C),
    onSecondaryContainer = Color(0xFFCFF7E8),
    background = Color(0xFF0E1014),
    onBackground = Color(0xFFF2F4F8),
    surface = Color(0xFF1A1D24),
    onSurface = Color(0xFFF2F4F8),
    surfaceVariant = Color(0xFF262B36),
    onSurfaceVariant = Color(0xFFA0A8B8),
    surfaceContainerLow = Color(0xFF14171D),
    surfaceContainer = Color(0xFF1A1D24),
    surfaceContainerHigh = Color(0xFF222630),
    outline = Color(0xFF2C313E),
    outlineVariant = Color(0xFF232732),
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
