package app.ontime.sync

import android.content.Context
import app.ontime.R
import app.ontime.bkk.ApiException
import app.ontime.data.Where
import app.ontime.home.redrawWidgets
import app.ontime.notify.AlertNotes
import app.ontime.rules.Board
import app.ontime.rules.Line
import app.ontime.rules.LineTable
import app.ontime.rules.offline
import app.ontime.text.Lang

/** Android's part of a sync. */
internal class ThisPhone(private val c: Context) : Phone {
    override suspend fun position() = Where.current(c)
    override suspend fun redraw() = redrawWidgets(c)
    override fun stripCards() = app.ontime.home.stripCards(c)
    override fun announce(boards: Map<String, Board>) = AlertNotes.check(c, boards)
    override fun reason(e: Throwable) = errorText(c, e)
    override fun direction(line: Line) = LineTable[line.id]?.ends?.last() ?: Lang.wrap(c).getString(R.string.dir_one)
}

/** Describes an error in the app's language. */
fun errorText(context: Context, e: Throwable): String {
    val c = Lang.wrap(context)
    return if (offline(e)) c.getString(R.string.err_offline) else when (e) {
        is ApiException -> when {
            e.res != 0 && e.arg != null -> c.getString(e.res, e.arg)
            e.res != 0 -> c.getString(e.res)
            else -> e.message ?: c.getString(R.string.err_bkk)
        }
        is java.net.SocketTimeoutException -> c.getString(R.string.err_timeout)
        is java.io.IOException -> c.getString(R.string.err_network)
        else -> e.message ?: c.getString(R.string.err_unknown)
    }
}
