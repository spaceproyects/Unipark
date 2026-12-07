package co.edu.univalle.unipark.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class StatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color
)

val LightStatusColors = StatusColors(
    success = SuccessGreen,
    successContainer = SuccessContainerGreen,
    onSuccessContainer = OnSuccessContainerGreen,
    warning = WarningYellow,
    warningContainer = WarningContainerYellow,
    onWarningContainer = OnWarningContainerYellow,
    info = InfoBlue,
    infoContainer = InfoContainerBlue,
    onInfoContainer = OnInfoContainerBlue
)

val DarkStatusColors = StatusColors(
    success = Color(0xFF81C784),
    successContainer = Color(0xFF1B5E20),
    onSuccessContainer = Color(0xFFC8E6C9),
    warning = Color(0xFFFFB74D),
    warningContainer = Color(0xFFE65100),
    onWarningContainer = Color(0xFFFFE0B2),
    info = Color(0xFF4FC3F7),
    infoContainer = Color(0xFF01579B),
    onInfoContainer = Color(0xFFB3E5FC)
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = UnivalleRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF410002),
    background = LightBackground,
    onBackground = Color(0xFF1A1C1E),
    surface = LightSurface,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFDFE2EB),
    onSurfaceVariant = Color(0xFF43474E)
)

private val DarkColorScheme = darkColorScheme(
    primary = UnivalleRedDark,
    onPrimary = Color(0xFF68000F),
    primaryContainer = Color(0xFF93001C),
    onPrimaryContainer = Color(0xFFFFDAD6),
    background = DarkBackground,
    onBackground = Color(0xFFE2E2E6),
    surface = DarkSurface,
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C7CF)
)

@Composable
fun UniparkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = UniparkShapes,
            content = content
        )
    }
}
