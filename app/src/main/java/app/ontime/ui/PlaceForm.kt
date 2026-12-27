package app.ontime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.data.Addresses
import app.ontime.data.FoundAddress
import app.ontime.data.Where
import app.ontime.data.store
import app.ontime.home.redrawPlaces
import app.ontime.rules.Place
import app.ontime.rules.newId
import app.ontime.text.DEFAULT_PLACE_ICON
import app.ontime.text.PLACE_ICONS
import app.ontime.text.placeIcon
import app.ontime.text.placeName

private const val NAME_MAX = 20

/** Keeps a chosen address when the screen is rotated. */
private val SpotSaver = listSaver<FoundAddress?, Any>(
    save = { a -> if (a == null) emptyList() else listOf(a.text, a.lat, a.lon) },
    restore = { l -> if (l.isEmpty()) null else FoundAddress(l[0] as String, l[1] as Double, l[2] as Double) },
)

/**
 * Adds or changes a place: its name, icon and address. Name and icon of [Place.HOME] are fixed, so choosing its
 * address saves it at once.
 */
@Composable
fun PlaceForm(placeId: String, place: Place?, onCancel: () -> Unit, onRemove: (() -> Unit)? = null, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val home = placeId == Place.HOME
    var name by rememberSaveable { mutableStateOf(place?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(place?.icon?.ifEmpty { null } ?: DEFAULT_PLACE_ICON) }
    var spot by rememberSaveable(stateSaver = SpotSaver) { mutableStateOf(place?.let { FoundAddress(it.address, it.lat, it.lon) }) }

    fun save(a: FoundAddress) {
        ctx.store.choices.setPlace(if (home) Place(placeId, a.text, a.lat, a.lon) else Place(placeId, a.text, a.lat, a.lon, name.trim(), icon))
        redrawPlaces(ctx)
        onSaved()
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (home) Text(stringResource(R.string.place_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            else {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(NAME_MAX) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.place_name)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                )
                IconPicker(icon) { icon = it }
                spot?.let { Text(stringResource(R.string.place_chosen, it.text), color = okGreen(), fontWeight = FontWeight.Medium) }
            }
            AddressSearch { if (home) save(it) else spot = it }
            val missing = when {
                home -> null
                name.isBlank() && spot == null -> R.string.place_needs_both
                name.isBlank() -> R.string.place_needs_name
                spot == null -> R.string.place_needs_address
                else -> null
            }
            if (missing != null) Text(stringResource(missing), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!home) Button(enabled = missing == null, onClick = { spot?.let { save(it) } }) {
                    Text(stringResource(R.string.action_save))
                }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel)) }
                if (onRemove != null) TextButton(onClick = onRemove) {
                    Text(stringResource(R.string.place_remove), color = MaterialTheme.colorScheme.error)
                }
            }
            Text(
                stringResource(R.string.place_privacy), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPicker(chosen: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.place_icon), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PLACE_ICONS.forEach { (id, look) ->
                val on = id == chosen
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background)
                        .selectable(selected = on, role = Role.RadioButton, onClick = { onPick(id) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(look.image), contentDescription = stringResource(look.label), modifier = Modifier.size(24.dp),
                        tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Finds a position by its address, or takes the current one. */
@Composable
private fun AddressSearch(onFound: (FoundAddress) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val locationOn = stored { it.choices.useLocation } && onReturn { Where.hasPermission(it) }
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf(emptyList<FoundAddress>()) }

    fun choose(a: FoundAddress) {
        found = emptyList()
        text = ""
        onFound(a)
    }
    fun search() {
        if (text.isBlank() || busy) return
        busy = true; note = null; found = emptyList()
        scope.launch {
            try {
                found = Addresses.find(ctx, text.trim())
                if (found.isEmpty()) note = ctx.getString(R.string.place_none)
            } catch (e: java.io.IOException) {
                note = ctx.getString(R.string.place_failed)
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.place_address)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { search() }),
        )
        OutlinedButton(onClick = { search() }, enabled = text.isNotBlank() && !busy) { Text(stringResource(R.string.place_search)) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        note?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        found.forEach { a ->
            HorizontalDivider()
            Text(a.text, modifier = Modifier.fillMaxWidth().clickable { choose(a) }.padding(vertical = 10.dp))
        }
        if (locationOn) TextButton(enabled = !busy, onClick = {
            busy = true; note = null
            scope.launch {
                val p = Where.recent(ctx)
                busy = false
                if (p != null) choose(FoundAddress(ctx.getString(R.string.place_here_name), p.lat, p.lon))
                else note = ctx.getString(R.string.route_no_position)
            }
        }) { Text(stringResource(R.string.place_here)) }
    }
}

/** Selects the place of a button on the home screen, or adds one. */
@Composable
fun PlaceConfigScreen(current: String, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val places = stored { it.choices.places }
    var adding by rememberSaveable { mutableStateOf(false) }
    val newId = remember { places.newId() }
    Scaffold { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                stringResource(if (adding) R.string.place_new else R.string.place_which), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            if (adding) {
                PlaceForm(newId, null, onCancel = { adding = false }) { onPick(newId) }
                return@Column
            }
            // Home is offered even without an address, which is then requested by the first tap
            val home = places.firstOrNull { it.id == Place.HOME }
            (listOf(Place.HOME to home) + places.filter { it.id != Place.HOME }.map { it.id to it }).forEach { (id, p) ->
                Card(Modifier.fillMaxWidth().clickable { onPick(id) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(painterResource(placeIcon(p)), contentDescription = null)
                        Column(Modifier.weight(1f)) {
                            Text(placeName(ctx, p), fontWeight = FontWeight.Bold)
                            if (p != null) Text(p.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (id == current) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = okGreen())
                    }
                }
            }
            OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.place_add)) }
        }
    }
}

/** Buttons of all places on the main screen, and one to add a place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceButtons(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val places = stored { it.choices.places }
    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val home = places.firstOrNull { it.id == Place.HOME }
        (listOf(Place.HOME to home) + places.filter { it.id != Place.HOME }.map { it.id to it }).forEach { (id, p) ->
            OutlinedButton(onClick = { onOpen(id) }) {
                Icon(painterResource(placeIcon(p)), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(placeName(ctx, p), modifier = Modifier.padding(start = 8.dp))
            }
        }
        TextButton(onClick = { onOpen(places.newId()) }) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.place_add), modifier = Modifier.padding(start = 8.dp))
        }
    }
}
