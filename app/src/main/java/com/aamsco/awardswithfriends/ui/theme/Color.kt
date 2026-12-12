package com.aamsco.awardswithfriends.ui.theme

import androidx.compose.ui.graphics.Color

// Primary - Blue (matches iOS)
val Blue80 = Color(0xFF93C5FD)  // Light mode on dark surface
val Blue40 = Color(0xFF3B82F6)  // Primary blue

// Secondary
val BlueGrey80 = Color(0xFFA5B4FC)
val BlueGrey40 = Color(0xFF6366F1)

// Tertiary - Gold/Trophy color
val Gold80 = Color(0xFFFCD34D)
val Gold40 = Color(0xFFD97706)

// Status colors
val Success = Color(0xFF22C55E)
val Error = Color(0xFFEF4444)
val Warning = Color(0xFFF59E0B)

// Surface colors - Dark theme
val DarkBackground = Color(0xFF0A0A0F)
val DarkSurface = Color(0xFF12121A)
val DarkSurfaceVariant = Color(0xFF1E1E2E)

// Surface colors - Light theme
val LightBackground = Color(0xFFFAFAFA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)

// Text colors
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF94A3B8)
val TextTertiary = Color(0xFF64748B)

val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)
val TextTertiaryLight = Color(0xFF94A3B8)

// Nominee poster grid: the user's current pick (border and tick badge).
// Matches the iOS poster grid. Only used for the pick; other greens keep their meanings.
val PickGreenDark = Color(0xFF30D158)
val PickGreenLight = Color(0xFF1F9D45)

// Winner gold and the locked orange. The bright colours pass as text on dark backgrounds, but on
// light ones they are about 1.2:1 (gold on its tinted badge) and 2:1 (orange), so text in light
// theme uses darker shades that pass WCAG AA (4.5:1). Gold fills and trophy icons keep WinnerGold.
val WinnerGold = Color(0xFFFFD700)
val WinnerGoldTextLight = Color(0xFF7A5F00)
val LockedOrange = Color(0xFFFF9800)
val LockedOrangeLight = Color(0xFFA35200)
