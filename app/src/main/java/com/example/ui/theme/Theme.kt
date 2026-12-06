package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val CyberDarkColorScheme = darkColorScheme(
    primary = MatrixMint,
    onPrimary = MatrixMintDark,
    primaryContainer = CyberSurfaceElevated,
    onPrimaryContainer = MatrixMint,
    secondary = CyberCyan,
    onSecondary = CyberObsidian,
    secondaryContainer = CyberCyanContainer,
    onSecondaryContainer = CyberCyan,
    tertiary = AmberSignal,
    onTertiary = CyberObsidian,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberSignal,
    error = AlertCoral,
    onError = CyberObsidian,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral,
    background = CyberObsidian,
    onBackground = TextPrimary,
    surface = CyberSurface,
    onSurface = TextPrimary,
    surfaceVariant = CyberSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = CyberBorder,
    outlineVariant = CyberBorderStrong
)

val CyberShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun CyberLabTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = CyberDarkColorScheme,
        typography = CyberTypography,
        shapes = CyberShapes,
        content = content
    )
}
