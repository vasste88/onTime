package app.ontime.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import app.ontime.R
import app.ontime.notify.reminders
import app.ontime.rules.Leave
import app.ontime.rules.NextLeave
import app.ontime.rules.leaveFor
import app.ontime.rules.remindedBy
import app.ontime.text.hm

@StringRes
private fun greeting(now: Long): Int = when (Instant.ofEpochSecond(now).atZone(ZoneId.systemDefault()).hour) {
    in 4..8 -> R.string.greet_morning
    in 9..17 -> R.string.greet_day
    else -> R.string.greet_evening
}

/**
 * Panel of the main screen: a greeting and when to leave for [n], if there is anything to leave for. A tap opens its
 * card. [chosen] tells whether the user selected the card; [onAuto] returns to the one to leave for first. [top] is the
 * height of the status bar.
 */
@Composable
fun MainHeader(
    n: NextLeave?, chosen: Boolean, now: Long, top: Dp, reminder: Leave?,
    onRemind: (Leave, Boolean) -> Unit, onOpen: (NextLeave) -> Unit, onAuto: () -> Unit, onSettings: () -> Unit,
) {
    val ctx = LocalContext.current
    Panel(top, onClick = n?.let { { onOpen(it) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(greeting(now)), color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                style = if (n != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
            )
            IconButton(onClick = onSettings) {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.action_settings), tint = Color.White)
            }
        }
        if (n == null) return@Panel
        val dep = n.catch.dep
        val on = dep.remindedBy(reminder)
        LeaveTime(
            n.leaveAt, now, walkKnown = n.walkKnown, on = on,
            onRemind = { onRemind(leaveFor(n.fav, n.catch, ctx.reminders.leadS), !on) }, onOpen = { onOpen(n) },
            corner = { if (chosen) AutoButton(onAuto) },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LineChip(dep.line)
                Text(
                    "→ ${dep.head}", color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false),
                )
                Text("· ${hm(dep.t)}", color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Shows that the user selected the card; a tap returns to the one to leave for first. */
@Composable
private fun AutoButton(onClick: () -> Unit) {
    Text(
        stringResource(R.string.head_chosen) + "  ✕", color = Color.White, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f))
            .clickable(onClickLabel = stringResource(R.string.head_auto), role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
