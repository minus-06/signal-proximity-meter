package com.minus.signalmeter.data

import com.minus.signalmeter.SPEED_TEST_MAX_MB
import com.minus.signalmeter.SPEED_TEST_SECONDS
import com.minus.signalmeter.SPEED_TEST_URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicLong

class ServerBusyException(code: Int) : IOException("Speed test server answered $code")

/** Downloads throwaway data for a few seconds and times it. */
class SpeedTest(
    private val url: String = SPEED_TEST_URL,
    private val maxBytes: Long = SPEED_TEST_MAX_MB * 1_000_000L,
) {
    /** Throws [IOException] when there is no working internet. */
    suspend fun run(onProgress: (Double) -> Unit): SpeedResult = withContext(Dispatchers.IO) {
        val delayMs = measureDelay()
        val received = AtomicLong()
        val open = ConcurrentLinkedQueue<HttpURLConnection>()
        val points = mutableListOf(SpeedPoint(0.0, 0))
        val start = System.nanoTime()
        coroutineScope {
            // Several at once, as apps do; a single download often can't fill a fast line.
            val downloads = List(3) { launch { download(received, open) } }
            try {
                while (points.last().seconds < SPEED_TEST_SECONDS && downloads.any { it.isActive }) {
                    withTimeoutOrNull(500) { downloads.joinAll() }
                    points += SpeedPoint((System.nanoTime() - start) / 1e9, received.get())
                    onProgress(mbps(points[points.size - 2], points.last()))
                }
            } finally {
                downloads.forEach { it.cancel() }
                // Unblocks reads that are waiting on a stalled network.
                open.forEach { it.disconnect() }
            }
        }
        speedResult(points, delayMs)
    }

    private suspend fun download(received: AtomicLong, open: MutableCollection<HttpURLConnection>) {
        val buffer = ByteArray(64 * 1024)
        while (currentCoroutineContext().isActive && received.get() < maxBytes) {
            val connection = connect(25_000_000)
            open += connection
            try {
                connection.inputStream.use { input ->
                    while (currentCoroutineContext().isActive && received.get() < maxBytes) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        received.addAndGet(count.toLong())
                    }
                }
            } catch (e: IOException) {
                // Closing the connection at the end of the test also lands here.
                if (currentCoroutineContext().isActive) throw e
            } finally {
                connection.disconnect()
                open -= connection
            }
        }
    }

    /** Middle of five tiny requests; the slow first one, which sets up the connection, is ignored. */
    private fun measureDelay(): Int = List(6) {
        val start = System.nanoTime()
        connect(0).inputStream.use { it.readBytes() }
        ((System.nanoTime() - start) / 1_000_000).toInt()
    }.drop(1).sorted()[2]

    private fun connect(bytes: Long): HttpURLConnection {
        val connection = URL("$url/__down?bytes=$bytes").openConnection() as HttpURLConnection
        connection.connectTimeout = 5_000
        connection.readTimeout = 5_000
        connection.useCaches = false
        // Compressed data would make the line look faster than it is.
        connection.setRequestProperty("Accept-Encoding", "identity")
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) {
            connection.disconnect()
            throw ServerBusyException(code)
        }
        return connection
    }
}
