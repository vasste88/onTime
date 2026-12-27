package app.ontime.bkk

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine

/** Response to a request; [body] is empty unless [code] is 200. */
internal class HttpAnswer(val code: Int, val body: String)

/**
 * Performs a GET request. When cancelled, it returns at once and the connection is closed in the background, as a
 * blocked connection would otherwise hold up the caller until its timeout.
 */
internal suspend fun httpGet(url: String, connectMs: Int, readMs: Int): HttpAnswer = suspendCancellableCoroutine { cont ->
    val io = Dispatchers.IO.asExecutor()
    val conn = URL(url).openConnection() as HttpURLConnection
    conn.connectTimeout = connectMs
    conn.readTimeout = readMs
    cont.invokeOnCancellation { io.execute { conn.disconnect() } }
    io.execute {
        cont.resumeWith(
            runCatching {
                try {
                    val code = conn.responseCode
                    HttpAnswer(code, if (code == 200) conn.inputStream.bufferedReader().use { it.readText() } else "")
                } finally {
                    conn.disconnect()
                }
            },
        )
    }
}
