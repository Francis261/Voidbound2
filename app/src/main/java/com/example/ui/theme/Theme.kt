package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VoidboundDarkScheme = darkColorScheme(
    primary = LanternAmber,
    onPrimary = VoidBlack,
    primaryContainer = LanternDim,
    onPrimaryContainer = LanternGold,
    secondary = PortalCyan,
    onSecondary = VoidBlack,
    secondaryContainer = PortalTeal,
    onSecondaryContainer = StarlightWhite,
    tertiary = RelicViolet,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = StarlightWhite,
    surface = AbyssSlate,
    onSurface = StarlightWhite,
    surfaceVariant = DeepObsidian,
    onSurfaceVariant = MistGrey,
    outline = PanelStroke,
    error = CrimsonThreat,
    onError = VoidBlack,
)

private val VoidboundShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = VoidboundDarkScheme,
        typography = Typography,
        shapes = VoidboundShapes,
        content = content,
    )
}
