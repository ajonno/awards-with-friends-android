package com.aamsco.awardswithfriends.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Colours for the Competitions-by-award screen. Text colours pass 4.5:1 on surfaceVariant cards in both themes. */
object CompetitionAwardColors {
    /** Gold used when an event type has no colour. */
    val FallbackEventColor = Color(0xFFC9A227)

    /** True when the current theme is dark (follows the theme, not the system setting). */
    @Composable @ReadOnlyComposable
    fun isDark(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    @Composable @ReadOnlyComposable
    fun link(): Color = if (isDark()) Color(0xFF93C5FD) else Color(0xFF1D4ED8)

    @Composable @ReadOnlyComposable
    fun status(kind: CompetitionStatusKind): Color = when (kind) {
        CompetitionStatusKind.ACTIVE -> if (isDark()) Color(0xFF4ADE80) else Color(0xFF166534)
        CompetitionStatusKind.VOTING_CLOSED -> if (isDark()) Color(0xFFFF9800) else Color(0xFFA35200)
        CompetitionStatusKind.COMPLETED -> if (isDark()) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
        CompetitionStatusKind.CLOSED -> if (isDark()) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
        CompetitionStatusKind.INACTIVE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    @Composable @ReadOnlyComposable
    fun leaderboardFill(): Color = if (isDark()) Color(0xFF3A3220) else Color(0xFFFFF4CC)

    @Composable @ReadOnlyComposable
    fun leaderboardGlyph(): Color = if (isDark()) Color(0xFFFFD700) else Color(0xFF7A5F00)

    @Composable @ReadOnlyComposable
    fun inviteFill(): Color = if (isDark()) Color(0xFF1E2F48) else Color(0xFFDBEAFE)

    /** Filled button for "Create Competition": white text on this passes 4.5:1. */
    val CreateButtonFill = Color(0xFF1D4ED8)

    /** The event type's colour from "#c9a227" or "C9A227"; [FallbackEventColor] when missing or unreadable. */
    fun eventColor(hex: String?): Color {
        val digits = hex?.trim()?.removePrefix("#") ?: return FallbackEventColor
        if (digits.length != 6) return FallbackEventColor
        val allHex = digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        if (!allHex) return FallbackEventColor
        val value = digits.toLongOrNull(16) ?: return FallbackEventColor
        return Color(
            red = ((value shr 16) and 0xFF).toInt(),
            green = ((value shr 8) and 0xFF).toInt(),
            blue = (value and 0xFF).toInt()
        )
    }
}
