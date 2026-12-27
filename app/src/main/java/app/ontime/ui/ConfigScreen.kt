package app.ontime.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import app.ontime.R
import app.ontime.data.Choices
import app.ontime.data.Where
import app.ontime.rules.Favorite
import app.ontime.text.favDetail
import app.ontime.text.favTitle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigScreen(favs: List<Favorite>, onPick: (String) -> Unit, onOpenApp: () -> Unit) {
    val ctx = LocalContext.current
    // "Nearest" requires location
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onPick(Choices.NEAREST) }
    Scaffold { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.cfg_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (favs.isEmpty()) {
                Text(stringResource(R.string.cfg_none))
                Button(onClick = onOpenApp) { Text(stringResource(R.string.cfg_open)) }
            }
            if (favs.size > 1) Card(Modifier.fillMaxWidth().clickable {
                Where.use(ctx, true)
                if (Where.hasPermission(ctx)) onPick(Choices.NEAREST)
                else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.cfg_nearest), fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.cfg_nearest_desc), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            favs.forEach { f ->
                Card(Modifier.fillMaxWidth().clickable { onPick(f.id) }) {
                    Column(Modifier.padding(12.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { f.lines.forEach { LineChip(it.id) } }
                        Text(favTitle(ctx, f), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                        val detail = favDetail(ctx, f)
                        if (detail.isNotBlank()) Text(
                            detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
