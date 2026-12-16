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

/** Sizes from the prototype, mapped onto Material 3 roles. */
val AmalTypography = Typography(
    displayLarge = outfit(64, FontWeight.SemiBold, 1.0f, -0.03f),   // stepper number
    displayMedium = outfit(56, FontWeight.SemiBold, 1.0f, -0.03f),  // today's score
    displaySmall = outfit(36, FontWeight.SemiBold, 1.08f, -0.02f),  // onboarding title
    headlineLarge = outfit(32, FontWeight.SemiBold, 1.1f, -0.02f),  // duo score
    headlineMedium = outfit(28, FontWeight.SemiBold, 1.15f, -0.02f),// nafs name
    headlineSmall = outfit(26, FontWeight.SemiBold, 1.2f, -0.01f),  // screen header
    titleLarge = outfit(22, FontWeight.SemiBold, 1.25f),            // sheet title
    titleMedium = outfit(18, FontWeight.SemiBold, 1.3f),            // group card
    titleSmall = outfit(17, FontWeight.Medium, 1.3f),               // section
    bodyLarge = outfit(16, FontWeight.Normal, 1.5f),
    bodyMedium = outfit(15, FontWeight.Normal, 1.45f),
    bodySmall = outfit(13, FontWeight.Normal, 1.4f),
    labelLarge = outfit(16, FontWeight.SemiBold, 1.2f),             // buttons
    labelMedium = outfit(14, FontWeight.Medium, 1.3f),              // chips, segments
    labelSmall = outfit(12, FontWeight.Normal, 1.3f),               // tags, captions
)
