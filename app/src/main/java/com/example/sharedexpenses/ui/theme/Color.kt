package com.example.sharedexpenses.ui.theme

import androidx.compose.ui.graphics.Color

// Based on the lo-fi: dark grey buttons, light blue info cards, blue highlight text.

// Light
val Ink = Color(0xFF1F1F1F)
val Paper = Color(0xFFFAFAFA)
val White = Color(0xFFFFFFFF)
val Blue = Color(0xFF2F6FDB)
val BlueContainer = Color(0xFFE8F0FE)
val OnBlueContainer = Color(0xFF1A4FB0)
val Grey = Color(0xFF5F6368)
// Text field outline: at least 3:1 against the background (WCAG 1.4.11 non-text contrast).
val GreyLine = Color(0xFF8A8A8A)
val ErrorRed = Color(0xFFB3261E)
val ErrorContainer = Color(0xFFFCE8E6)
/** Fill of the lo-fi's light grey secondary buttons. */
val ButtonFill = Color(0xFFF5F5F5)
/** Neutral card (settled balance) and the thin card border. */
val NeutralContainer = Color(0xFFF1F3F4)
val GreyLineLight = Color(0xFFE3E3E3)

// Balance colours (only for the current user's own balance, never for prices).
// "I owe" is orange, not red: red already means error / failed sync.
val OwedText = Color(0xFF146C2E)
val OwedContainer = Color(0xFFE6F4EA)
val OwesText = Color(0xFF8F4700)
val OwesContainer = Color(0xFFFFF0E0)

// Dark
val InkDark = Color(0xFFEDEDED)
val PaperDark = Color(0xFF121212)
val SurfaceDark = Color(0xFF1E1E1E)
val BlueDark = Color(0xFF8AB4F8)
val BlueContainerDark = Color(0xFF1E2A3D)
val OnBlueContainerDark = Color(0xFFC9DCFF)
val GreyDark = Color(0xFFB0B0B0)
val GreyLineDark = Color(0xFF6F6F6F)
val ErrorRedDark = Color(0xFFF2B8B5)
val ErrorContainerDark = Color(0xFF601410)
val ButtonFillDark = Color(0xFF262626)
val NeutralContainerDark = Color(0xFF2A2A2A)
val GreyLineLightDark = Color(0xFF3A3A3A)

val OwedTextDark = Color(0xFF81C995)
val OwedContainerDark = Color(0xFF17331F)
val OwesTextDark = Color(0xFFFFB77C)
val OwesContainerDark = Color(0xFF3D2610)
