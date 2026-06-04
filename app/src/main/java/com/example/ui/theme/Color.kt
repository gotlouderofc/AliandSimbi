package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// --- Natural Tones High-Fidelity Color Palette ---
val OrganicCream = Color(0xFFFDFCF7)         // Warm alabaster background
val OrganicSand = Color(0xFFF5F2ED)          // Gutter / workspace sand shade
val ClassicSage = Color(0xFF5A5A40)          // Forest moss / sage primary accent
val MossGreen = Color(0xFF8A8A6F)            // Beautiful earthy mid-tone sage
val EarthLinen = Color(0xFFE6E2D3)           // Warm linen border / highlight line
val DeepCharcoalOak = Color(0xFF1D1B16)       // Soft charcoal-oak warm slate text
val FlaxenSandToolbar = Color(0xFFEDE9DE)     // Bottom formatting toolbar/bar background
val TerracottaRed = Color(0xFFC05656)         // Earthy brick red accent

// Compatibility bindings for existing files
val DeepInk = OrganicCream                   // Maps midnight to premium alabaster
val SlateVelvet = OrganicSand                // Maps secondary background to sandstone
val SoftPaper = Color(0xFFFFFFFF)             // Pure paper background

// Material 3 Primary and feedback accents
val PrimaryCap = ClassicSage                 // Maps amber accent to sage green
val SecondaryTeal = MossGreen                // Maps secondary teal to moss green
val TertiaryCoral = TerracottaRed            // Maps coral feedback to terracotta red

val DarkBackground = DeepCharcoalOak
val DarkSurface = Color(0xFF2A2822)
val DarkSurfaceVariant = Color(0xFF23221C)
val OnSurfaceWhite = Color(0xFFEBE6DD)
val SoftGrayText = Color(0xFF7A7565)
val BorderVelvet = EarthLinen
