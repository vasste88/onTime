package app.ontime.ui

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.ontime.R
import app.ontime.text.hm
import app.ontime.text.minsTo

// The purple panel with the time to leave, shared by the main screen and the route screen

/** Color behind the status bar, where the panel starts. */
private val PanelTop = Color(0xFF3B0A4B)
private val PanelEnd = Color(0xFF7D2A99)
val PanelSoft = Color(0xFFE9D3F1)
private val PanelGreen = Color(0xFF98C421)

/** Time before leaving during which the bar fills up. */
private const val BAR_S = 15 * 60f

/**
 * A list that starts with a [Panel] behind the status bar and is refreshed by pulling it down. [content] receives the
 * height of the status bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PanelList(state: LazyListState, refreshing: Boolean, onRefresh: () -> Unit, content: LazyListScope.(status: Dp) -> Unit) {
    WhiteStatusBar()
    Scaffold { pad ->
        val pull = rememberPullToRefreshState()
        val sides = LocalLayoutDirection.current
        val status = pad.calculateTopPadding()
        PullToRefreshBox(
            refreshing, onRefresh = onRefresh, state = pull,
            modifier = Modifier.padding(start = pad.calculateStartPadding(sides), end = pad.calculateEndPadding(sides)),
            indicator = { PullToRefreshDefaults.Indicator(pull, refreshing, Modifier.align(Alignment.TopCenter).padding(top = status)) },
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = state,
                contentPadding = PaddingValues(bottom = pad.calculateBottomPadding() + 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) { content(status) }
            // Keeps the status bar readable once the panel is scrolled away
            val scrolled by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 } }
            if (scrolled) Box(Modifier.fillMaxWidth().height(status).background(PanelTop))
        }
    }
}

/** White symbols in the status bar while the panel is shown, as it is dark in both modes. */
@Composable
private fun WhiteStatusBar() {
    val view = LocalView.current
    val window = (LocalContext.current as? Activity)?.window ?: return
    val light = !isSystemInDarkTheme()
    DisposableEffect(light) {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = light }
    }
}

/** The purple panel; [top] is the height of the status bar. */
@Composable
fun Panel(top: Dp, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        .background(Brush.verticalGradient(listOf(PanelTop, PanelEnd)))
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(start = 20.dp, end = 8.dp, top = top + 4.dp, bottom = 20.dp),
    content = content,
)

/**
 * The time to leave in large type, [details], and the button for the reminder, which is [on] or off. A tap on the time
 * sets the reminder too. [onRemind] is null if there is nothing to be reminded of. [corner] is shown at the top right.
 */
@Composable
fun LeaveTime(
    leaveAt: Long, now: Long, walkKnown: Boolean = true, on: Boolean, onRemind: (() -> Unit)?, onOpen: () -> Unit = {},
    corner: @Composable () -> Unit = {}, details: @Composable () -> Unit,
) = Column(Modifier.padding(end = 12.dp, top = 4.dp)) {
    val m = minsTo(leaveAt, now).toInt()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (walkKnown) Icon(painterResource(R.drawable.ic_walk), contentDescription = null, tint = PanelSoft, modifier = Modifier.size(20.dp))
        if (m > 0 || !walkKnown) Text(
            stringResource(if (walkKnown) R.string.head_leave else R.string.head_departs),
            color = PanelSoft, style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.weight(1f))
        corner()
    }
    Text(
        when {
            m >= 60 -> stringResource(R.string.head_at, hm(leaveAt))
            m > 0 -> stringResource(R.string.head_in, m)
            walkKnown -> stringResource(R.string.strip_leave_now)
            else -> stringResource(R.string.now)
        },
        color = Color.White, fontWeight = FontWeight.Bold, fontSize = 42.sp, lineHeight = 48.sp, letterSpacing = (-1).sp,
        // Cancelling is left to the button, to avoid it by accident
        modifier = if (onRemind == null) Modifier else Modifier.clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = stringResource(if (on) R.string.head_card else R.string.remind_off)) { if (on) onOpen() else onRemind() },
    )
    Box(Modifier.padding(top = 6.dp)) { details() }
    LeaveBar(1f - (leaveAt - now) / BAR_S)
    if (onRemind != null) RemindButton(on, onRemind)
}

/** A bar that is full when it is time to leave. */
@Composable
private fun LeaveBar(part: Float) {
    val at by animateFloatAsState(part.coerceIn(0f, 1f), label = "leave")
    Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))) {
        Box(Modifier.fillMaxWidth(at).height(5.dp).clip(CircleShape).background(PanelGreen))
    }
}

/** Filled if the reminder is set, otherwise only outlined. */
@Composable
private fun RemindButton(on: Boolean, onClick: () -> Unit) {
    val ink = if (on) Ink else Color.White
    Row(
        Modifier.clip(CircleShape)
            .then(if (on) Modifier.background(PanelGreen) else Modifier.border(1.5.dp, PanelGreen, CircleShape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (on) R.drawable.ic_bell else R.drawable.ic_bell_outline), contentDescription = null,
            tint = ink, modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            stringResource(if (on) R.string.remind_on else R.string.remind_off), color = ink,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
        )
    }
}
