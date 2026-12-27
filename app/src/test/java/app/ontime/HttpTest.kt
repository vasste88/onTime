package app.ontime

import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.bkk.httpGet

class HttpTest {
    /** Runs [test] with the address of a server that sends [answer], or never answers if null. */
    private fun server(answer: String?, test: suspend (String) -> Unit) = ServerSocket(0).use { s ->
        thread(isDaemon = true) {
            runCatching {
                val c = s.accept()
                val head = c.getInputStream().bufferedReader()
                while (head.readLine().isNotEmpty()) Unit
                if (answer != null) c.getOutputStream().write(answer.toByteArray())
                if (answer != null) c.close()
            }
        }
        runBlocking { test("http://127.0.0.1:${s.localPort}/") }
    }

    @Test fun `returns the body, or only the code of an error`() {
        server("HTTP/1.1 200 OK\r\nContent-Length: 5\r\n\r\nhello") { httpGet(it, 1000, 1000).let { a -> assertEquals(200 to "hello", a.code to a.body) } }
        server("HTTP/1.1 503 Busy\r\nContent-Length: 5\r\n\r\nsorry") { httpGet(it, 1000, 1000).let { a -> assertEquals(503 to "", a.code to a.body) } }
    }

    @Test fun `a cancelled request does not wait for the server`() = server(null) {
        runBlocking {
            val job = launch { httpGet(it, 10_000, 10_000) }
            delay(200)
            assertTrue(measureTimeMillis { job.cancelAndJoin() } < 1000)
        }
    }
}
