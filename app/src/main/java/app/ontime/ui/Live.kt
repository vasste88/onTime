package app.ontime.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import app.ontime.data.Store
import app.ontime.data.store

// State holders for the screens

/** Observes a stored value. */
@Composable
fun <T> stored(read: (Store) -> T): T {
    val store = LocalContext.current.store
    val rev by store.changes.collectAsStateWithLifecycle()
    return remember(rev) { read(store) }
}

/** Observes a system state such as a permission, updated when the screen resumes. */
@Composable
fun <T> onReturn(read: (Context) -> T): T {
    val ctx = LocalContext.current
    var v by remember { mutableStateOf(read(ctx)) }
    LifecycleResumeEffect(Unit) {
        v = read(ctx)
        onPauseOrDispose { }
    }
    return v
}

/** Current time in epoch seconds, updated every 5 seconds. */
@Composable
fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis() / 1000
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            now = System.currentTimeMillis() / 1000
        }
    }
    return now
}
