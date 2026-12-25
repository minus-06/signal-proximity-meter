package com.minus.signalmeter.data

import android.util.AtomicFile
import com.minus.signalmeter.HISTORY_MAX
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** One stretch of time on one connection. Times are wall-clock milliseconds. */
data class ConnectionEntry(
    val key: String,
    val label: String,
    val start: Long,
    val end: Long,
    val dbm: Int? = null,
    val downloadMbps: Double? = null,
    val steadyMbps: Double? = null,
) {
    val type: SignalType get() = typeOf(key)

    /** A router has a separate key for each band, so Wi-Fi also matches by name. */
    fun sameLine(otherKey: String, otherLabel: String) =
        key == otherKey || (type == SignalType.WIFI && typeOf(otherKey) == SignalType.WIFI && label == otherLabel)

    fun isNow(now: Long) = now - end < 15_000
}

/** Connection history, newest first, kept in one small file on the phone. */
class ConnectionLog(file: File) {
    private val storage = AtomicFile(file)
    private val _entries = MutableStateFlow(read())
    val entries: StateFlow<List<ConnectionEntry>> = _entries.asStateFlow()
    private var savedAt = 0L
    private var unsaved = false

    /** Call regularly with every active connection; it extends the current entry or starts a new one. */
    @Synchronized
    fun update(active: List<ConnectionEntry>, now: Long) {
        if (active.isEmpty()) return
        var entries = _entries.value
        var added = false
        active.forEach { line ->
            val i = entries.indexOfFirst { it.sameLine(line.key, line.label) }
            val last = entries.getOrNull(i)
            if (last != null && now - last.end in 0..GAP_MS) {
                val updated = last.copy(key = line.key, label = line.label, end = now, dbm = line.dbm ?: last.dbm)
                entries = entries.toMutableList().also { it[i] = updated }
            } else {
                entries = listOf(line.copy(start = now, end = now)) + entries
                added = true
            }
        }
        publish(entries.sortedByDescending { it.end }.take(HISTORY_MAX))
        if (added || now - savedAt > SAVE_EVERY_MS) save(now)
    }

    @Synchronized
    fun addSpeed(link: InternetLink, result: SpeedResult) {
        val i = _entries.value.indexOfFirst { it.sameLine(link.key, link.label) }
        if (i < 0) return
        publish(
            _entries.value.toMutableList().also {
                it[i] = it[i].copy(downloadMbps = result.downloadMbps, steadyMbps = result.steadyMbps)
            },
        )
        save(System.currentTimeMillis())
    }

    @Synchronized
    fun clear() {
        publish(emptyList())
        save(System.currentTimeMillis())
    }

    @Synchronized
    fun save(now: Long) {
        if (!unsaved) return
        savedAt = now
        val json = JSONArray()
        _entries.value.forEach {
            json.put(
                JSONObject().put("key", it.key).put("label", it.label).put("start", it.start).put("end", it.end)
                    .putOpt("dbm", it.dbm).putOpt("mbps", it.downloadMbps).putOpt("steady", it.steadyMbps),
            )
        }
        val out = try {
            storage.startWrite()
        } catch (_: IOException) {
            return
        }
        try {
            out.write(json.toString().toByteArray())
            storage.finishWrite(out)
            unsaved = false
        } catch (_: IOException) {
            // Storage is full; the previous file stays intact.
            storage.failWrite(out)
        }
    }

    private fun publish(entries: List<ConnectionEntry>) {
        _entries.value = entries
        unsaved = true
    }

    private fun read(): List<ConnectionEntry> = try {
        val json = JSONArray(String(storage.readFully()))
        List(json.length()) { i ->
            json.getJSONObject(i).run {
                ConnectionEntry(
                    getString("key"), getString("label"), getLong("start"), getLong("end"),
                    if (has("dbm")) getInt("dbm") else null,
                    if (has("mbps")) getDouble("mbps") else null,
                    if (has("steady")) getDouble("steady") else null,
                )
            }
        }
    } catch (_: IOException) {
        emptyList()
    } catch (_: JSONException) {
        emptyList()
    }

    private companion object {
        /** Shorter breaks, such as a quick app switch, count as the same connection. */
        const val GAP_MS = 5 * 60_000L
        const val SAVE_EVERY_MS = 30_000L
    }
}
