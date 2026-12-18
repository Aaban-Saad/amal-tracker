package app.amaltracker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.amaltracker.R

/** Outfit, bundled in res/font (SIL Open Font License). */
val Outfit = FontFamily(
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
)

private fun outfit(size: Int, weight: FontWeight, line: Float = 1.3f, tracking: Float = 0f) = TextStyle(
    fontFamily = Outfit,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * line).sp,
    letterSpacing = tracking.em,
)

/** Sizes from the UI template, mapped onto Material 3 roles. Big numbers are set light. */
val AmalTypography = Typography(
    displayLarge = outfit(56, FontWeight.Normal, 1.0f, -0.03f),    // stepper number
    displayMedium = outfit(66, FontWeight.Normal, 0.95f, -0.04f),  // today's score
    displaySmall = outfit(36, FontWeight.SemiBold, 1.08f, -0.02f), // onboarding title
    headlineLarge = outfit(40, FontWeight.Normal, 1.1f, -0.02f),   // qalb mood, podium
    headlineMedium = outfit(28, FontWeight.SemiBold, 1.15f, -0.015f),
    headlineSmall = outfit(26, FontWeight.SemiBold, 1.15f, -0.01f),// screen header
    titleLarge = outfit(22, FontWeight.SemiBold, 1.2f),            // sheet title
    titleMedium = outfit(18, FontWeight.SemiBold, 1.3f),           // section, group card
    titleSmall = outfit(17, FontWeight.SemiBold, 1.3f),            // panel title
    bodyLarge = outfit(16, FontWeight.Normal, 1.4f),
    bodyMedium = outfit(15, FontWeight.Normal, 1.45f),
    bodySmall = outfit(13, FontWeight.Normal, 1.35f),
    labelLarge = outfit(16, FontWeight.SemiBold, 1.2f),            // buttons
    labelMedium = outfit(14, FontWeight.Medium, 1.3f),             // chips, segments
    labelSmall = outfit(12, FontWeight.Medium, 1.3f),              // tags, captions
)
