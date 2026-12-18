package app.amaltracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Corner radii from the UI template. Most controls are full pills. */
object AmalRadii {
    val Tile = 15.dp
    val Field = 16.dp
    val Option = 18.dp
    val Banner = 20.dp
    val Row = 22.dp
    val Card = 24.dp
    val Sheet = 32.dp
}

val PillShape = RoundedCornerShape(percent = 50)

val AmalShapes = Shapes(
    extraSmall = RoundedCornerShape(AmalRadii.Field),
    small = RoundedCornerShape(AmalRadii.Option),
    medium = RoundedCornerShape(AmalRadii.Card),
    large = RoundedCornerShape(AmalRadii.Sheet),
    extraLarge = RoundedCornerShape(AmalRadii.Sheet),
)

/** Spacing scale. Screens use 16 to 20dp side padding. */
object AmalSpacing {
    val screen = 16.dp
    val navHeight = 74.dp

    /** Gap between the floating tab bar and the system navigation bar. */
    val navBottom = 14.dp

    /**
     * How much room a tab's content leaves at the bottom so its last item
     * scrolls clear of the tab bar, plus a little breathing room. The system
     * navigation bar's own height (small with gestures, about 48dp with the
     * 3-button bar) is added on top of this with navigationBarsPadding().
     */
    val navClearance = navHeight + navBottom + 16.dp
}
