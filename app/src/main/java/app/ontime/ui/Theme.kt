package app.ontime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ontime.rules.Fresh
import app.ontime.rules.LineId
import app.ontime.text.lineColors
import app.ontime.text.lineEdge

// Colors from the BKK brand manual (2025)
val TramYellow = Color(0xFFFFD800)
val TroliRed = Color(0xFFE41F18)
val Ink = Color(0xFF1E1E1E)
/** Primary color, with a lighter variant for dark mode. */
val BkkPurple = Color(0xFF4C0E5F)
val BkkPurpleLight = Color(0xFFC455BA)
val BkkDarkGray = Color(0xFF5E6167)
/** Backgrounds and dark cards: grays with a hint of purple. */
private val LightPage = Color(0xFFF5F1F7)
private val DarkPage = Color(0xFF1B191D)
private val DarkCard = Color(0xFF29262C)

/** Color for a good state, with a lighter variant for dark mode. */
@Composable
fun okGreen() = if (isSystemInDarkTheme()) Color(0xFF98C421) else Color(0xFF00874B)

/** Color for warnings, with a darker variant for light mode. */
@Composable
fun warnYellow() = if (isSystemInDarkTheme()) TramYellow else Color(0xFFF8AB10)

/** Color of the dot that shows the age of the departure times. */
@Composable
fun freshColor(f: Fresh) = when (f) {
    Fresh.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    Fresh.GOOD -> okGreen()
    Fresh.AGING -> warnYellow()
    Fresh.OLD -> TroliRed
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme())
        darkColorScheme(
            primary = BkkPurpleLight, onPrimary = Color.White, secondary = TroliRed, error = TroliRed,
            background = DarkPage, surface = DarkPage, onBackground = Color.White, onSurface = Color.White,
            surfaceContainerHighest = DarkCard, onSurfaceVariant = Color(0xFFC6C6C6), outline = Color(0xFFA4A4A4),
        )
    else
        lightColorScheme(
            primary = BkkPurple, onPrimary = Color.White, secondary = TroliRed, error = TroliRed,
            background = LightPage, surface = LightPage, onBackground = Ink, onSurface = Ink,
            surfaceContainerHighest = Color.White, onSurfaceVariant = BkkDarkGray, outline = Color(0xFFC6C6C6),
        )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun LineChip(line: LineId, big: Boolean = false) {
    val (bg, fg) = lineColors(line)
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .background(Color(bg), shape)
            .then(lineEdge(line)?.let { Modifier.border(1.dp, Color(it), shape) } ?: Modifier)
            .padding(horizontal = if (big) 10.dp else 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(line.sn, color = Color(fg), fontWeight = FontWeight.Bold, fontSize = if (big) 24.sp else 15.sp)
    }
}
