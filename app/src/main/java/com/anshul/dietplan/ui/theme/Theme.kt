package com.anshul.dietplan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.anshul.dietplan.domain.usecase.ResolvedDayDiet

private val Light = lightColorScheme(
    primary = Color(0xFF1B5E45), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDC), onPrimaryContainer = Color(0xFF06291C),
    secondary = Color(0xFF9A5B00), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEFE5), onSecondaryContainer = Color(0xFF10291F),
    tertiary = Color(0xFF2F6690),
    background = Color(0xFFF6F8F5), onBackground = Color(0xFF171D1A),
    surface = Color(0xFFF6F8F5), onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFE3E9E4), onSurfaceVariant = Color(0xFF49544E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEDF1EC), surfaceContainerHigh = Color(0xFFE8EDE7),
    surfaceContainerHighest = Color(0xFFE2E8E2),
    outline = Color(0xFF75807A), outlineVariant = Color(0xFFD5DDD7)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FD5B4), onPrimary = Color(0xFF003825),
    primaryContainer = Color(0xFF12503A), onPrimaryContainer = Color(0xFFCDEBDC),
    secondary = Color(0xFFFFBA61), onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF24463A), onSecondaryContainer = Color(0xFFDDEFE5),
    tertiary = Color(0xFF9CCBF5),
    background = Color(0xFF0F1412), onBackground = Color(0xFFDFE4E0),
    surface = Color(0xFF0F1412), onSurface = Color(0xFFDFE4E0),
    surfaceVariant = Color(0xFF3F4944), onSurfaceVariant = Color(0xFFBEC9C2),
    surfaceContainerLowest = Color(0xFF0A0F0D), surfaceContainerLow = Color(0xFF181D1A),
    surfaceContainer = Color(0xFF1C211E), surfaceContainerHigh = Color(0xFF262B29),
    surfaceContainerHighest = Color(0xFF313633),
    outline = Color(0xFF89938C), outlineVariant = Color(0xFF333D38)
)

private fun typography() = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold)
    )
}

@Composable
fun DietTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = typography(),
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp)
        ),
        content = content
    )
}

/** Gradient and label for each kind of day. All gradients are dark enough for white text. */
data class DayStyle(val label: String, val short: String, val start: Color, val end: Color)

fun ResolvedDayDiet.style() = when (this) {
    ResolvedDayDiet.NON_VEG_ALLOWED ->
        DayStyle("Non-veg allowed", "Non-veg", Color(0xFF8C2F23), Color(0xFFB4532A))
    ResolvedDayDiet.EGGS_ONLY ->
        DayStyle("Eggetarian day", "Eggs", Color(0xFF7A4A00), Color(0xFF9C6500))
    ResolvedDayDiet.PURE_VEG ->
        DayStyle("Pure veg day", "Veg", Color(0xFF123F36), Color(0xFF26704F))
    ResolvedDayDiet.FALAHARI_VRAT ->
        DayStyle("Falahari vrat", "Vrat", Color(0xFF4A2A6B), Color(0xFF70468F))
    ResolvedDayDiet.CUSTOM ->
        DayStyle("Custom plan", "Custom", Color(0xFF1C4260), Color(0xFF2F6690))
}
