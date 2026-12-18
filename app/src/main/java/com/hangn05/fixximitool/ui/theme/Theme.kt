package com.hangn05.fixximitool.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class FixXimiPalette(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val brand: Color,
    val onBrand: Color,
    val brandContainer: Color,
    val onBrandContainer: Color,
    val accentViolet: Color,
    val accentCyan: Color,
    val accentPink: Color,
    val success: Color,
    val successContainer: Color,
    val successCardSurface: Color,
    val onSuccessContainer: Color,
    val brandCardSurface: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color
)

private val LightPalette = FixXimiPalette(
    background = Color(0xFFF3F4FA),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEEF0FA),
    border = Color(0xFFDCE1F5),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    brand = Color(0xFF4F46E5),
    onBrand = Color(0xFFFFFFFF),
    brandContainer = Color(0xFFE8EAFF),
    onBrandContainer = Color(0xFF2E269E),
    accentViolet = Color(0xFF7C3AED),
    accentCyan = Color(0xFF06B6D4),
    accentPink = Color(0xFFEC4899),
    success = Color(0xFF059669),
    successContainer = Color(0xFFD1FAE5),
    successCardSurface = Color(0xFFEAFBF2),
    onSuccessContainer = Color(0xFF065F46),
    brandCardSurface = Color(0xFFEEF0FF),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF92400E),
    danger = Color(0xFFE11D48),
    dangerContainer = Color(0xFFFFE4E6),
    onDangerContainer = Color(0xFF9F1239)
)

private val DarkPalette = FixXimiPalette(
    background = Color(0xFF0B0F1E),
    surface = Color(0xFF151B30),
    surfaceMuted = Color(0xFF1E2642),
    border = Color(0xFF2D3860),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    brand = Color(0xFF818CF8),
    onBrand = Color(0xFF0F172A),
    brandContainer = Color(0xFF252A59),
    onBrandContainer = Color(0xFFE0E7FF),
    accentViolet = Color(0xFFA78BFA),
    accentCyan = Color(0xFF22D3EE),
    accentPink = Color(0xFFF472B6),
    success = Color(0xFF10B981),
    successContainer = Color(0xFF064E3B),
    successCardSurface = Color(0xFF0D2C25),
    onSuccessContainer = Color(0xFFA7F3D0),
    brandCardSurface = Color(0xFF1B2142),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0xFF451A03),
    onWarningContainer = Color(0xFFFDE68A),
    danger = Color(0xFFFB7185),
    dangerContainer = Color(0xFF4C0519),
    onDangerContainer = Color(0xFFFFE4E6)
)

val LocalFixXimiPalette = staticCompositionLocalOf { LightPalette }

private val LightMaterialColors = lightColorScheme(
    primary = LightPalette.brand,
    onPrimary = LightPalette.onBrand,
    primaryContainer = LightPalette.brandContainer,
    onPrimaryContainer = LightPalette.onBrandContainer,
    secondary = LightPalette.success,
    onSecondary = Color.White,
    secondaryContainer = LightPalette.successContainer,
    onSecondaryContainer = LightPalette.onSuccessContainer,
    tertiary = LightPalette.accentPink,
    tertiaryContainer = LightPalette.warningContainer,
    onTertiaryContainer = LightPalette.onWarningContainer,
    error = LightPalette.danger,
    errorContainer = LightPalette.dangerContainer,
    onErrorContainer = LightPalette.onDangerContainer,
    background = LightPalette.background,
    onBackground = LightPalette.textPrimary,
    surface = LightPalette.surface,
    onSurface = LightPalette.textPrimary,
    surfaceVariant = LightPalette.surfaceMuted,
    onSurfaceVariant = LightPalette.textSecondary,
    outline = LightPalette.border
)

private val DarkMaterialColors = darkColorScheme(
    primary = DarkPalette.brand,
    onPrimary = DarkPalette.onBrand,
    primaryContainer = DarkPalette.brandContainer,
    onPrimaryContainer = DarkPalette.onBrandContainer,
    secondary = DarkPalette.success,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = DarkPalette.successContainer,
    onSecondaryContainer = DarkPalette.onSuccessContainer,
    tertiary = DarkPalette.accentPink,
    tertiaryContainer = DarkPalette.warningContainer,
    onTertiaryContainer = DarkPalette.onWarningContainer,
    error = DarkPalette.danger,
    errorContainer = DarkPalette.dangerContainer,
    onErrorContainer = DarkPalette.onDangerContainer,
    background = DarkPalette.background,
    onBackground = DarkPalette.textPrimary,
    surface = DarkPalette.surface,
    onSurface = DarkPalette.textPrimary,
    surfaceVariant = DarkPalette.surfaceMuted,
    onSurfaceVariant = DarkPalette.textSecondary,
    outline = DarkPalette.border
)

private val FixXimiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun FixXimiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colorScheme = if (darkTheme) DarkMaterialColors else LightMaterialColors

    CompositionLocalProvider(LocalFixXimiPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = FixXimiShapes,
            content = content
        )
    }
}

@Composable
fun AuroraGradientCard(
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors = gradientColors))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = size.height * 0.65f,
                center = Offset(size.width * 0.92f, size.height * 0.15f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.09f),
                radius = size.height * 0.45f,
                center = Offset(size.width * 0.12f, size.height * 0.92f)
            )
        }
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
fun SwissCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalFixXimiPalette.current.surface,
    borderColor: Color = LocalFixXimiPalette.current.border,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun GlowingIconBadge(
    icon: ImageVector,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

@Composable
fun GradientPillButton(
    text: String,
    gradientColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null
) {
    val activeColors = if (enabled) {
        gradientColors
    } else {
        listOf(Color(0xFF94A3B8), Color(0xFF64748B))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.6f)
            .background(Brush.horizontalGradient(activeColors))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun SwissStatusPill(
    text: String,
    containerColor: Color = LocalFixXimiPalette.current.surfaceMuted,
    contentColor: Color = LocalFixXimiPalette.current.textSecondary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = CircleShape
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
