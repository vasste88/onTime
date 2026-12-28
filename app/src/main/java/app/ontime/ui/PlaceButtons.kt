package app.ontime.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ontime.R
import app.ontime.rules.Place
import app.ontime.rules.newId
import app.ontime.rules.withHome
import app.ontime.text.placeIcon
import app.ontime.text.placeName

/** Buttons of all places on the main screen, like those on the home screen, and one to add a place. */
@Composable
fun PlaceButtons(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val places = stored { it.choices.places }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
        places.withHome().forEach { (id, p) ->
            RoundButton(placeName(ctx, p), { onOpen(id) }) {
                Image(painterResource(R.drawable.place_disc), contentDescription = null, modifier = Modifier.size(54.dp))
                // The house fills less of its square than the other icons
                Icon(
                    painterResource(placeIcon(p)), contentDescription = null, tint = Color.White,
                    modifier = Modifier.size(if (id == Place.HOME) 25.dp else 21.dp),
                )
            }
        }
        val color = MaterialTheme.colorScheme.primary
        RoundButton(stringResource(R.string.place_new), { onOpen(places.newId()) }) {
            Box(
                Modifier.size(54.dp).drawBehind {
                    val w = 2.dp.toPx()
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
                    drawCircle(color, radius = (size.minDimension - w) / 2, style = Stroke(w, pathEffect = dash))
                },
            )
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun RoundButton(name: String, onClick: () -> Unit, disc: @Composable () -> Unit) {
    Column(
        Modifier.width(88.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.Center) { disc() }
        Text(
            name, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 5.dp, start = 4.dp, end = 4.dp),
        )
    }
}
