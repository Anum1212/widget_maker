package dev.widgetmaker.editor.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val StudioDark = darkColorScheme(
    primary = Color(0xFFB4A8FF),
    onPrimary = Color(0xFF1E1250),
    primaryContainer = Color(0xFF3B2F7A),
    onPrimaryContainer = Color(0xFFE6E0FF),
    secondary = Color(0xFF7FE0D3),
    background = Color(0xFF0E0F13),
    surface = Color(0xFF15161B),
    surfaceContainer = Color(0xFF1B1C22),
    surfaceContainerHigh = Color(0xFF22232A),
    surfaceContainerHighest = Color(0xFF2A2B33),
    onSurface = Color(0xFFF1F1F5),
    onSurfaceVariant = Color(0xFFA9AAB6),
    outline = Color(0xFF4A4B57),
    outlineVariant = Color(0xFF2E2F38),
)

private val StudioLight = lightColorScheme(
    primary = Color(0xFF5B4BDB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E0FF),
    onPrimaryContainer = Color(0xFF1E1250),
    secondary = Color(0xFF00897B),
    background = Color(0xFFF7F7FA),
    surface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF2F2F6),
    surfaceContainerHigh = Color(0xFFECECF1),
    surfaceContainerHighest = Color(0xFFE5E5EC),
    onSurface = Color(0xFF15161B),
    onSurfaceVariant = Color(0xFF5D5E6B),
    outline = Color(0xFFC4C5D0),
    outlineVariant = Color(0xFFE1E1E8),
)

/** Studio colors that are not part of Material: snap guides and data-chip hues. */
object StudioColors {
    val GuideAlign = Color(0xFFFF3D9A)
    val GuideSpacing = Color(0xFF00C2FF)
    val Selection = Color(0xFF7C6CFF)
    val ChipTime = Color(0xFF4F8CFF)
    val ChipDate = Color(0xFF9B6BFF)
    val ChipBattery = Color(0xFF2EC27E)
    val ChipWeather = Color(0xFFFF9F2E)
    val ChipMedia = Color(0xFFFF5C93)
    val ChipCalendar = Color(0xFFE05555)
    val ChipSteps = Color(0xFF26A69A)
    val ChipState = Color(0xFF8A8D99)
}

@Composable
fun StudioTheme(dark: Boolean = isSystemInDarkTheme(), dynamic: Boolean = true, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            (if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)).let {
                // Keep the high-contrast studio surfaces and take only the accent from the wallpaper.
                val base = if (dark) StudioDark else StudioLight
                base.copy(primary = it.primary, onPrimary = it.onPrimary, primaryContainer = it.primaryContainer, onPrimaryContainer = it.onPrimaryContainer, secondary = it.secondary)
            }
        dark -> StudioDark
        else -> StudioLight
    }
    val type = Typography(
        titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        bodyMedium = TextStyle(fontSize = 14.sp),
        bodySmall = TextStyle(fontSize = 12.sp),
    )
    val shapes = Shapes(
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
}
