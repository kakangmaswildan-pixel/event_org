package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class EoStatusColors(
    val completed: Color,
    val completedContainer: Color,
    val inProgress: Color,
    val inProgressContainer: Color,
    val delayed: Color,
    val delayedContainer: Color,
    val skipped: Color,
    val skippedContainer: Color,
    val upcoming: Color,
    val upcomingContainer: Color,
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val livePulse: Color,
    val offlineWarning: Color,
    val offlineWarningContainer: Color,
)

private val LightStatusColors = EoStatusColors(
    completed = StatusCompletedLight,
    completedContainer = StatusCompletedContainerLight,
    inProgress = StatusInProgressLight,
    inProgressContainer = StatusInProgressContainerLight,
    delayed = StatusDelayedLight,
    delayedContainer = StatusDelayedContainerLight,
    skipped = StatusSkippedLight,
    skippedContainer = StatusSkippedContainerLight,
    upcoming = StatusUpcomingLight,
    upcomingContainer = StatusUpcomingContainerLight,
    income = StatusCompletedLight,
    incomeContainer = StatusCompletedContainerLight,
    expense = ErrorRed,
    expenseContainer = ErrorContainerLight,
    livePulse = StatusLivePulse,
    offlineWarning = StatusDelayedLight,
    offlineWarningContainer = StatusDelayedContainerLight,
)

private val DarkStatusColors = EoStatusColors(
    completed = StatusCompletedDark,
    completedContainer = StatusCompletedContainerDark,
    inProgress = StatusInProgressDark,
    inProgressContainer = StatusInProgressContainerDark,
    delayed = StatusDelayedDark,
    delayedContainer = StatusDelayedContainerDark,
    skipped = StatusSkippedDark,
    skippedContainer = StatusSkippedContainerDark,
    upcoming = StatusUpcomingDark,
    upcomingContainer = StatusUpcomingContainerDark,
    income = StatusCompletedDark,
    incomeContainer = StatusCompletedContainerDark,
    expense = DarkVenueError,
    expenseContainer = DarkVenueErrorContainer,
    livePulse = StatusLivePulse,
    offlineWarning = StatusDelayedDark,
    offlineWarningContainer = StatusDelayedContainerDark,
)

val LocalEoStatusColors = staticCompositionLocalOf { LightStatusColors }

private val EoLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = IndigoOnPrimary,
    primaryContainer = IndigoPrimaryContainer,
    onPrimaryContainer = IndigoOnPrimaryContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealSecondaryContainer,
    onSecondaryContainer = TealOnSecondaryContainer,
    tertiary = AmberTertiary,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberTertiaryContainer,
    onTertiaryContainer = AmberOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val EoLiveDarkColorScheme = darkColorScheme(
    primary = DarkVenuePrimary,
    onPrimary = DarkVenueOnPrimary,
    primaryContainer = DarkVenuePrimaryContainer,
    onPrimaryContainer = DarkVenueOnPrimaryContainer,
    secondary = DarkVenueSecondary,
    onSecondary = DarkVenueOnSecondary,
    secondaryContainer = DarkVenueSecondaryContainer,
    onSecondaryContainer = DarkVenueOnSecondaryContainer,
    tertiary = StatusDelayedDark,
    onTertiary = DarkVenueBackground,
    tertiaryContainer = StatusDelayedContainerDark,
    onTertiaryContainer = AmberTertiaryContainer,
    background = DarkVenueBackground,
    onBackground = DarkVenueOnBackground,
    surface = DarkVenueSurface,
    onSurface = DarkVenueOnSurface,
    surfaceVariant = DarkVenueSurfaceVariant,
    onSurfaceVariant = DarkVenueOnSurfaceVariant,
    outline = DarkVenueOutline,
    outlineVariant = DarkVenueOutlineVariant,
    error = DarkVenueError,
    onError = DarkVenueBackground,
    errorContainer = DarkVenueErrorContainer,
    onErrorContainer = DarkVenueOnErrorContainer,
)

val EoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun EoManagerTheme(
    liveDarkMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (liveDarkMode) EoLiveDarkColorScheme else EoLightColorScheme
    val statusColors = if (liveDarkMode) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalEoStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EoTypography,
            shapes = EoShapes,
            content = content
        )
    }
}
