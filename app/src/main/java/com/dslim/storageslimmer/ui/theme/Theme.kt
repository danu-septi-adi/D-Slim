package com.dslim.storageslimmer.ui.theme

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

// Palette matching logo_CG_oktagon.png: Bold Orange (#F46A00), Charcoal Black (#1A1A1A), Clean White (#FFFFFF)
private val LightColors = lightColorScheme(
    primary = Color(0xFFE85D04),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5D0),
    onPrimaryContainer = Color(0xFF331400),
    secondary = Color(0xFF2B2B2B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECEAE8),
    onSecondaryContainer = Color(0xFF1A1A1A),
    tertiary = Color(0xFFFF8826),
    background = Color(0xFFFAF9F7),
    onBackground = Color(0xFF181818),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181818),
    surfaceVariant = Color(0xFFF2EFEA),
    onSurfaceVariant = Color(0xFF524B45),
    outline = Color(0xFFD6CEC6),
    outlineVariant = Color(0xFFE6DFD8)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A33),
    onPrimary = Color(0xFF331400),
    primaryContainer = Color(0xFF5C2600),
    onPrimaryContainer = Color(0xFFFFE5D0),
    secondary = Color(0xFFD4D0CC),
    onSecondary = Color(0xFF1E1E1E),
    secondaryContainer = Color(0xFF2E2A27),
    onSecondaryContainer = Color(0xFFF2EFEA),
    background = Color(0xFF121212),
    onBackground = Color(0xFFF5F3F0),
    surface = Color(0xFF1C1B1A),
    onSurface = Color(0xFFF5F3F0),
    surfaceVariant = Color(0xFF282624),
    onSurfaceVariant = Color(0xFFC8C0B8)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp)
)

@Composable
fun StorageSlimmerTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
