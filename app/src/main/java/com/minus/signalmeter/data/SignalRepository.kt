package com.minus.signalmeter.data

import android.content.Context
import android.os.SystemClock
import com.minus.signalmeter.DEFAULT_ALPHA
import com.minus.signalmeter.widget.updateWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.math.roundToInt

/** Runs the radios while someone is watching and turns their readings into UI state. */
@OptIn(ExperimentalCoroutinesApi::class)
class SignalRepository(private val context: Context, private val store: PrefsStore) {
    // One thread at a time, so the maps and tracker below need no locks.
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val ble = BleScanner(context)
    private val wifi = WifiScanner(context)
    private val cell = CellScanner(context)
    private val bluetooth = BluetoothLinks(context)
    private val log = ConnectionLog(File(context.filesDir, "history.json"))

    private val _prefs = MutableStateFlow<Prefs?>(null)
    private val _status = MutableStateFlow(RadioStatus())
    private val _devices = MutableStateFlow<List<ScannedDevice>>(emptyList())
    private val _meter = MutableStateFlow(MeterState())
    private val _internet = MutableStateFlow<InternetLink?>(null)

    /** Null until storage has been read. */
    val prefs: StateFlow<Prefs?> = _prefs.asStateFlow()
    val status: StateFlow<RadioStatus> = _status.asStateFlow()
    val devices: StateFlow<List<ScannedDevice>> = _devices.asStateFlow()
    val meter: StateFlow<MeterState> = _meter.asStateFlow()
    val internet: StateFlow<InternetLink?> = _internet.asStateFlow()
    val history: StateFlow<List<ConnectionEntry>> = log.entries

    private class Seen(var latest: Sample, val tracker: SignalTracker)

    private val seen = HashMap<String, Seen>()
    private var bluetoothLinks: Map<String, String?> = emptyMap()
    private var watchers = 0
    private var scanJob: Job? = null
    private var stopJob: Job? = null
    private var hideJob: Job? = null
    private val onScreen = MutableStateFlow(false)

    init {
        scope.launch {
            store.prefs.collect {
                val changed = it.target?.key != _prefs.value?.target?.key || it.targetLabel != _prefs.value?.targetLabel
                _prefs.value = it
                publishMeter()
                if (changed) updateWidgets(context)
            }
        }
    }

    /** Off screen, only the locked device is scanned, and less often. */
    @Synchronized
    fun setOnScreen(visible: Boolean) {
        hideJob?.cancel()
        if (visible) {
            onScreen.value = true
        } else {
            // Longer than the wait in stopWatching, so closing the app never starts a new scan.
            hideJob = scope.launch {
                delay(3_000)
                onScreen.value = false
            }
        }
    }

    fun addSpeed(link: InternetLink, result: SpeedResult) = log.addSpeed(link, result)
    fun clearHistory() = log.clear()

    @Synchronized
    fun startWatching() {
        watchers++
        stopJob?.cancel()
        stopJob = null
        if (scanJob?.isActive != true) scanJob = scope.launch { scan() }
    }

    /** Scanning ends shortly after the last watcher leaves, so nothing runs in the background. */
    @Synchronized
    fun stopWatching() {
        watchers = (watchers - 1).coerceAtLeast(0)
        if (watchers > 0) return
        stopJob = scope.launch {
            // Android blocks apps that restart BLE scans too often; ride out brief switches.
            delay(1_500)
            log.save(System.currentTimeMillis())
            scanJob?.cancel()
            scanJob = null
        }
    }

    private suspend fun scan() = coroutineScope {
        launch {
            while (isActive) {
                _status.value = context.radioStatus()
                publishDevices()
                delay(if (onScreen.value) 1_000 else 5_000)
            }
        }
        launch {
            while (isActive) {
                publishMeter()
                delay(if (onScreen.value) 250 else 1_000)
            }
        }
        launch {
            combine(_status, onScreen, _prefs.map { it?.target?.key }.distinctUntilChanged()) { status, visible, key ->
                Triple(status, visible, key.takeIf { !visible })
            }.distinctUntilChanged().collectLatest { (status, visible, only) ->
                fun wanted(type: SignalType) = visible || (only != null && typeOf(only) == type)
                coroutineScope {
                    bluetoothLinks = emptyMap()
                    if (status.bleReady && wanted(SignalType.BLE)) {
                        launch { ble.samples(only?.removePrefix("ble:")).collect(::onSample) }
                    }
                    if (status.bleReady) launch {
                        bluetooth.connected().collect { links ->
                            (links.keys - bluetoothLinks.keys).forEach { launch { context.recordPlace(it, links[it], connected = true) } }
                            bluetoothLinks = links
                        }
                    }
                    if (status.wifiReady && wanted(SignalType.WIFI)) launch { wifi.samples().collect(::onSample) }
                    if (status.cellReady && wanted(SignalType.CELL)) launch { cell.samples().collect(::onSample) }
                }
            }
        }
    }

    private fun onSample(sample: Sample) {
        val entry = seen.getOrPut(sample.key) { Seen(sample, SignalTracker()) }
        val previous = entry.tracker.last
        if (previous != null && sample.timeMs <= previous.timeMs) return
        entry.latest = sample.copy(name = sample.name ?: entry.latest.name)
        entry.tracker.add(sample.rssi, sample.timeMs, _prefs.value?.alpha ?: DEFAULT_ALPHA)
    }

    private fun publishDevices() {
        val now = SystemClock.elapsedRealtime()
        val targetKey = _prefs.value?.target?.key
        seen.entries.removeAll { (key, entry) ->
            val limit = if (entry.latest.type == SignalType.WIFI) 75_000L else 15_000L
            key != targetKey && now - entry.latest.timeMs > limit
        }
        val wifiKey = wifi.connectedKey()
        val internet = context.internetLink(wifiKey)?.let { it.copy(label = seen[it.key]?.latest?.name ?: it.label) }
        _internet.value = internet
        logConnections(internet)
        fun linkOf(key: String) = when {
            key == internet?.key -> Link.INTERNET
            key == wifiKey || key in bluetoothLinks || key.startsWith(SIM_KEY) -> Link.CONNECTED
            else -> Link.NONE
        }
        val heard = seen.values
            .filter { now - it.latest.timeMs <= 75_000L }
            .map {
                ScannedDevice(
                    key = it.latest.key,
                    type = it.latest.type,
                    name = it.latest.name,
                    detail = it.latest.detail,
                    dbm = it.tracker.last!!.smoothed.roundToInt(),
                    link = linkOf(it.latest.key),
                )
            }
        val heardKeys = heard.map { it.key }.toSet()
        val silent = bluetoothLinks.filterKeys { it !in heardKeys }.map { (key, name) ->
            ScannedDevice(key, SignalType.BLE, name, key.removePrefix("ble:"), null, Link.CONNECTED)
        }
        _devices.value = (heard + silent).sortedWith(
            compareByDescending<ScannedDevice> { it.link }.thenByDescending { it.dbm?.let(it.type::level) ?: Int.MIN_VALUE },
        )
    }

    private fun logConnections(internet: InternetLink?) {
        val now = System.currentTimeMillis()
        val lines = listOfNotNull(internet?.takeIf { it.key != OTHER_LINK }) +
            bluetoothLinks.map { (key, name) -> InternetLink(key, name ?: key.removePrefix("ble:")) }
        log.update(
            lines.map { ConnectionEntry(it.key, it.label, now, now, seen[it.key]?.tracker?.last?.smoothed?.roundToInt()) },
            now,
        )
    }

    private fun publishMeter() {
        val prefs = _prefs.value ?: return
        val target = prefs.target
        if (target == null) {
            _meter.value = MeterState()
            return
        }
        val now = SystemClock.elapsedRealtime()
        val tracker = seen[target.key]?.tracker
        val last = tracker?.last
        val slowWifi = target.type == SignalType.WIFI && wifi.throttled && wifi.connectedKey() != target.key
        val age = last?.let { now - it.timeMs }
        val live = age != null && age <= if (slowWifi) 45_000L else 8_000L
        fun shown(p: HistoryPoint) = if (prefs.smoothing) p.smoothed else p.raw.toFloat()
        _meter.value = MeterState(
            target = target,
            label = prefs.targetLabel.orEmpty(),
            dbm = last?.takeIf { live }?.let { shown(it).roundToInt() },
            rawDbm = last?.takeIf { live }?.raw,
            trend = if (live) tracker!!.trend() else Trend.STEADY,
            history = tracker?.history(now).orEmpty().map {
                (1f - (now - it.timeMs).toFloat() / HISTORY_MS).coerceIn(0f, 1f) to shown(it) + target.type.offset
            },
            live = live,
            samples = tracker?.history(now)?.size ?: 0,
            secondsSinceSeen = age?.let { (it / 1000).toInt() },
            slowWifi = slowWifi,
        )
    }

    /** Copies what the meter shows onto the widgets when the user leaves the app. */
    fun syncWidgets() {
        scope.launch {
            val state = _meter.value
            val key = state.target?.key ?: return@launch
            val dbm = state.dbm ?: return@launch
            store.saveReading(key, WidgetReading(dbm, state.trend, System.currentTimeMillis()))
            updateWidgets(context)
        }
    }

    /** Takes one fresh reading for the widgets. Returns false if the device was not heard. */
    suspend fun measureOnce(): Boolean = withContext(dispatcher) {
        val prefs = store.prefs.first()
        val target = prefs.target ?: return@withContext false
        val startedAt = SystemClock.elapsedRealtime()
        // A Wi-Fi scan is one reading; BLE needs a few to average out the jitter.
        val wanted = if (target.type == SignalType.WIFI) 1 else 4
        fun fresh() = seen[target.key]?.tracker?.history(startedAt + HISTORY_MS)
            .orEmpty().filter { it.timeMs >= startedAt }
        startWatching()
        try {
            withTimeoutOrNull(8_000) {
                while (fresh().size < wanted) delay(200)
            }
        } finally {
            stopWatching()
        }
        // Android may refuse a new Wi-Fi scan; a result from the last minute still counts,
        // but it is stamped with the time it was really heard.
        val oldest = if (target.type == SignalType.WIFI) startedAt - 60_000 else startedAt
        val heard = seen[target.key]?.tracker?.last?.takeIf { it.timeMs >= oldest }
        val dbm = heard?.smoothed?.roundToInt()
        val age = heard?.let { SystemClock.elapsedRealtime() - it.timeMs } ?: 0
        val before = prefs.reading?.dbm
        val trend = if (dbm != null && before != null) {
            SignalTracker.trendOf(before.toFloat(), dbm.toFloat())
        } else {
            Trend.STEADY
        }
        store.saveReading(target.key, WidgetReading(dbm, trend, System.currentTimeMillis() - age))
        updateWidgets(context)
        dbm != null
    }
}
