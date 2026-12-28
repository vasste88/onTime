package app.ontime.ui

import android.app.Activity
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.ontime.BuildConfig
import app.ontime.R
import app.ontime.data.store
import app.ontime.notify.canExact
import app.ontime.notify.exactSettings
import app.ontime.notify.reminders
import app.ontime.sync.Sched
import app.ontime.text.Lang

/** Options for the lead time of the reminder, in minutes. */
private val leadOptions = listOf(0, 1, 2, 3, 5, 10)

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val builtIn = BuildConfig.BKK_KEY
    var ownKey by remember { mutableStateOf(ctx.store.choices.ownKey) }
    // Displayed selection; an own key takes effect once saved
    var useOwn by remember { mutableStateOf(ownKey.isNotBlank() || builtIn.isBlank()) }
    var field by remember { mutableStateOf("") }

    fun saveOwn() {
        if (field.isBlank()) return
        ctx.store.choices.ownKey = field
        ownKey = field.trim()
        field = ""
        Sched.now(ctx)
    }

    Scaffold { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.action_settings), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onBack) { Text(stringResource(R.string.action_done)) }
                }
                Text(
                    stringResource(R.string.settings_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Spacer(Modifier.height(12.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.sync_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        SyncStatusRow(hasKey = ownKey.isNotBlank() || builtIn.isNotBlank())
                        OutlinedButton(onClick = {
                            ctx.store.known.busy = true
                            Sched.now(ctx)
                            Toast.makeText(ctx, ctx.getString(R.string.toast_syncing), Toast.LENGTH_SHORT).show()
                        }) { Text(stringResource(R.string.action_sync_now)) }
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                LocationCard()
            }
            item {
                Spacer(Modifier.height(12.dp))
                LeadCard()
            }
            item {
                Spacer(Modifier.height(12.dp))
                AlertNotesCard()
            }
            item {
                Spacer(Modifier.height(12.dp))
                LanguageCard()
            }
            item {
                Spacer(Modifier.height(12.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp).selectableGroup()) {
                        Text(stringResource(R.string.key_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.key_desc),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))

                        KeyOption(
                            selected = !useOwn, enabled = builtIn.isNotBlank(),
                            title = stringResource(R.string.key_builtin),
                            detail = stringResource(if (builtIn.isNotBlank()) R.string.key_builtin_yes else R.string.key_builtin_no),
                        ) {
                            useOwn = false
                            if (ownKey.isNotBlank()) {
                                ctx.store.choices.ownKey = ""
                                ownKey = ""
                                Sched.now(ctx)
                            }
                        }
                        KeyOption(
                            selected = useOwn, enabled = true,
                            title = stringResource(R.string.key_own),
                            detail = stringResource(R.string.key_own_desc),
                        ) { useOwn = true }

                        if (useOwn) {
                            Text(
                                when {
                                    ownKey.isNotBlank() -> stringResource(R.string.key_own_in_use)
                                    builtIn.isNotBlank() -> stringResource(R.string.key_own_pending)
                                    else -> stringResource(R.string.key_own_needed)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 48.dp, bottom = 8.dp),
                            )
                            Row(Modifier.padding(start = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = field, onValueChange = { field = it }, singleLine = true,
                                    label = { Text(stringResource(if (ownKey.isNotBlank()) R.string.key_replace else R.string.key_paste)) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { saveOwn() }),
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(enabled = field.isNotBlank(), onClick = { saveOwn() }) { Text(stringResource(R.string.action_save)) }
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.tips_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        listOf(
                            stringResource(R.string.tip_add),
                            stringResource(R.string.lines_hint),
                            stringResource(R.string.tip_tap),
                            stringResource(R.string.tip_long),
                            stringResource(R.string.tip_remind),
                            stringResource(R.string.tip_choose),
                            stringResource(R.string.tip_shortcuts),
                        ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
                        // Returns to the main screen, which shows the guide
                        TextButton(onClick = { ctx.store.choices.onboarded = false; onBack() }, modifier = Modifier.padding(top = 8.dp)) {
                            Text(stringResource(R.string.ob_replay))
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.disclaimer), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 16.dp),
                )
                DataSource()
            }
        }
    }
}

/** The credit required by the license of BKK's data, with a link to the license. */
@Composable
private fun DataSource() {
    val text = stringResource(R.string.data_source)
    val license = "CC BY 4.0"
    val start = text.indexOf(license)
    val style = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Text(
        buildAnnotatedString {
            append(text)
            addLink(
                LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/", TextLinkStyles(style)),
                start, start + license.length,
            )
        },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** Setting for the lead time of reminders. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun LeadCard() {
    val ctx = LocalContext.current
    val lead = stored { it.choices.leadMin }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.lead_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.lead_desc), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                leadOptions.forEach { m ->
                    FilterChip(
                        selected = m == lead,
                        onClick = {
                            ctx.reminders.setLeadMin(m)
                        },
                        label = { Text(if (m == 0) stringResource(R.string.lead_zero) else stringResource(R.string.min_short, m)) },
                    )
                }
            }
            // Reminders may be delayed without exact alarms
            val exact = onReturn { canExact(it) }
            if (!exact) {
                Text(
                    stringResource(R.string.exact_off), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp),
                )
                TextButton(onClick = { ctx.startActivity(exactSettings(ctx)) }) { Text(stringResource(R.string.exact_allow)) }
            }
        }
    }
}

/** Setting for the app's language. */
@Composable
private fun LanguageCard() {
    val ctx = LocalContext.current
    val current = remember { Lang.current(ctx) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).selectableGroup()) {
            Text(stringResource(R.string.lang_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Lang.OPTIONS.forEach { tag ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(selected = tag == current, role = Role.RadioButton, onClick = {
                            if (tag == current) return@selectable
                            Lang.set(ctx, tag)
                            Sched.now(ctx) // Updates the widgets
                            // Android 13 and later recreate activities, except when changing from the default to
                            // the system language
                            if (Build.VERSION.SDK_INT < 33 || tag.isEmpty()) (ctx as? Activity)?.recreate()
                        })
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = tag == current, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(
                            when (tag) {
                                "hu" -> R.string.lang_hu
                                "en" -> R.string.lang_en
                                else -> R.string.lang_system
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyOption(selected: Boolean, enabled: Boolean, title: String, detail: String, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
