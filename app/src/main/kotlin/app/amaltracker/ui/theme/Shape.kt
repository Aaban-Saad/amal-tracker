package app.amaltracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Corner radii from the prototype. Most controls are full pills. */
object AmalRadii {
    val Field = 16.dp
    val Option = 18.dp
    val Fab = 20.dp
    val Tile = 22.dp
    val Card = 24.dp
    val Sheet = 32.dp
    val Nav = 34.dp
}

val PillShape = RoundedCornerShape(percent = 50)

val AmalShapes = Shapes(
    extraSmall = RoundedCornerShape(AmalRadii.Field),
    small = RoundedCornerShape(AmalRadii.Option),
    medium = RoundedCornerShape(AmalRadii.Card),
    large = RoundedCornerShape(AmalRadii.Sheet),
    extraLarge = RoundedCornerShape(AmalRadii.Sheet),
)

/** Spacing scale. Screens use 20dp side padding, cards 10dp apart. */
object AmalSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val screen = 20.dp
    val xl = 24.dp
    val navHeight = 68.dp
    val navInset = 22.dp
}
