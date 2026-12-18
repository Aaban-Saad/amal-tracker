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
}
