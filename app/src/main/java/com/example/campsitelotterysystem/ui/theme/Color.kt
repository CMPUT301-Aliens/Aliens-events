package com.example.campsitelotterysystem.ui.theme

import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Palette taken from the Figma storyboard
// ---------------------------------------------------------------------------
val BrandOrange = Color(0xFFEE9B55)       // headers, primary buttons, selected tabs
val BrandOrangeDark = Color(0xFFE8742A)   // "Administrator" role button, strong accents
val BrandOrangeLight = Color(0xFFFCE6D1)  // soft chips, selected rows, open calendar days
val EntrantYellow = Color(0xFFF2C94C)     // "Entrant" role button
val CreamBackground = Color(0xFFF5F2EC)   // screen background
val CardSurface = Color(0xFFFFFFFF)       // cards
val FieldSurface = Color(0xFFF7F4EF)      // grey-cream input boxes inside cards
val CardBorder = Color(0xFFE6E0D6)        // thin card / field borders
val Charcoal = Color(0xFF2B2B2B)          // dark "View / Edit Campsite" buttons, body text
val MutedText = Color(0xFF7A746B)         // captions, labels
val SuccessGreen = Color(0xFF6DBE8C)      // "Save Changes", "Confirm & Reserve", "Send"
val SuccessGreenLight = Color(0xFFDFF3E6) // "Confirmed" / "Completed" chips
val DangerRed = Color(0xFFEE827C)         // delete / remove / ban / decline
val DangerRedLight = Color(0xFFFCE3E1)    // "Cancelled" chips
val BlockedGrey = Color(0xFFE6E2DA)       // blocked calendar days
val CampsiteOrange = Color(0xFFF5954B)
val CampsiteOrangeDark = Color(0xFFD87830)

// Old template colours, kept so any file that still imports them compiles.
val Purple80 = BrandOrangeLight
val PurpleGrey80 = CardBorder
val Pink80 = DangerRedLight
val Purple40 = BrandOrange
val PurpleGrey40 = Charcoal
val Pink40 = DangerRed
