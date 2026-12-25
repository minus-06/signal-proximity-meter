package com.minus.signalmeter

import com.minus.signalmeter.data.ServerBusyException
import com.minus.signalmeter.data.SpeedPoint
import com.minus.signalmeter.data.SpeedTest
import com.minus.signalmeter.data.best
import com.minus.signalmeter.data.speedResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class SpeedTestTest {
    private fun line(rates: List<Double>): List<SpeedPoint> {
        var bytes = 0L
        return listOf(SpeedPoint(0.0, 0)) + rates.mapIndexed { i, mbps ->
            bytes += (mbps * 1_000_000 / 8 / 2).toLong()
            SpeedPoint((i + 1) * 0.5, bytes)
        }
    }

    @Test fun steadyLineIgnoresTheSlowStart() {
        val result = speedResult(line(listOf(1.0, 5.0) + List(10) { 30.0 }), 20)
        assertEquals(30.0, result.downloadMbps, 0.1)
        assertEquals("Steady", result.steadiness)
    }

    @Test fun dipsLowerTheStableLevelOnly() {
        val result = speedResult(line(List(12) { if (it % 3 == 0) 6.0 else 40.0 }), 20)
        val youtube = AppNeed("YouTube", listOf(20.0 to "4K", 5.0 to "1080p"))
        assertEquals("4K", youtube.best(result.downloadMbps))
        assertEquals("1080p", youtube.best(result.steadyMbps))
        assertEquals("Unsteady", result.steadiness)
        assertEquals("Too slow", youtube.best(0.0))
    }

    /** A tiny web server that sends as many bytes as the address asks for. */
    private fun serve(status: Int, test: (String) -> Unit) {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: IOException) {
                    break
                }
                thread(isDaemon = true) { answer(socket, status) }
            }
        }
        server.use { test("http://127.0.0.1:${it.localPort}") }
    }

    private fun answer(socket: Socket, status: Int) = socket.use {
        try {
            val lines = it.getInputStream().bufferedReader()
            var left = lines.readLine().substringAfter("bytes=").substringBefore(" ").toLong()
            while (lines.readLine().isNotEmpty()) Unit
            val out = it.getOutputStream()
            out.write("HTTP/1.1 $status X\r\nContent-Length: $left\r\nConnection: close\r\n\r\n".toByteArray())
            val block = ByteArray(16 * 1024)
            while (left > 0) {
                val n = minOf(left, block.size.toLong()).toInt()
                out.write(block, 0, n)
                left -= n
                Thread.sleep(2)
            }
        } catch (_: IOException) {
            // The app hung up, as it should once it has enough data.
        }
    }

    @Test fun stopsAtTheDataLimit() = serve(200) { url ->
        var updates = 0
        val start = System.nanoTime()
        val result = runBlocking { SpeedTest(url, maxBytes = 20_000_000).run { updates++ } }
        assertTrue("${result.downloadMbps}", result.downloadMbps > 5)
        assertTrue(updates > 0)
        assertTrue((System.nanoTime() - start) / 1e9 < SPEED_TEST_SECONDS + 3)
    }

    @Test fun reportsProblems() {
        serve(429) { url -> assertThrows(ServerBusyException::class.java) { runBlocking { SpeedTest(url).run {} } } }
        assertThrows(IOException::class.java) { runBlocking { SpeedTest("http://127.0.0.1:1").run {} } }
    }
}
