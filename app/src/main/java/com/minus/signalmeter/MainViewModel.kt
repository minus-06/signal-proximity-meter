package com.minus.signalmeter

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minus.signalmeter.data.BackgroundMode
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.PrefsStore
import com.minus.signalmeter.data.ServerBusyException
import com.minus.signalmeter.data.SignalRepository
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.SpeedTest
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.feedback.Feedback
import com.minus.signalmeter.data.findStatus
import com.minus.signalmeter.data.recordPlace
import com.minus.signalmeter.feedback.FeedbackInput
import com.minus.signalmeter.feedback.FindSound
import com.minus.signalmeter.ui.SpeedState
import com.minus.signalmeter.widget.RefreshWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store: PrefsStore = app.signalApp.store
    val repository: SignalRepository = app.signalApp.repository
    private val feedback = Feedback(app)
    private var feedbackJob: Job? = null
    private var speedJob: Job? = null
    private val _find = MutableStateFlow(FindSound())
    val find: StateFlow<FindSound> = _find.asStateFlow()
    private val _speed = MutableStateFlow(SpeedState())
    val speed: StateFlow<SpeedState> = _speed.asStateFlow()

    /** Called when the app comes on screen: radios and feedback only ever run in that window. */
    fun onStart() {
        repository.setOnScreen(true)
        repository.startWatching()
        feedbackJob = viewModelScope.launch {
            feedback.run {
                val prefs = repository.prefs.value
                val looking = _find.value
                val place = looking.key?.let { prefs?.places?.get(it) }
                if (place != null) return@run looking.input(findStatus(place, repository.devices.value))
                FeedbackInput(repository.meter.value.level, prefs?.sound == true, prefs?.haptics == true)
            }
        }
    }

    fun onStop() {
        feedbackJob?.cancel()
        _find.update { it.copy(ring = false) }
        // Leaving the app stops the test, so it never spends data unseen.
        speedJob?.cancel()
        repository.syncWidgets()
        repository.stopWatching()
        repository.setOnScreen(false)
    }

    fun testSpeed() {
        if (speedJob?.isActive == true) return
        val before = _speed.value
        speedJob = viewModelScope.launch {
            val link = repository.internet.value
            _speed.value = SpeedState(running = true)
            _speed.value = try {
                val result = SpeedTest().run { mbps -> _speed.update { it.copy(samples = it.samples + mbps) } }
                if (link != null) repository.addSpeed(link, result)
                SpeedState(result = result, link = link, samples = _speed.value.samples)
            } catch (_: ServerBusyException) {
                before.copy(error = "The test server is busy. Try again in a few minutes.")
            } catch (_: IOException) {
                before.copy(error = "The internet dropped or isn't working. Check your connection and try again.")
            } catch (e: CancellationException) {
                _speed.value = before
                throw e
            }
        }
    }

    fun stopSpeedTest() {
        speedJob?.cancel()
    }

    fun clearHistory() = repository.clearHistory()

    /** While a key is set, sound follows that device instead of the locked one. */
    fun find(sound: FindSound) {
        _find.value = sound
    }

    fun rememberPlaces(on: Boolean) = save {
        setRememberPlaces(on)
        // Starts with what is connected right now, so there is something to see at once.
        if (on) {
            repository.devices.value.filter { it.type == SignalType.BLE && it.link != Link.NONE }
                .forEach { getApplication<Application>().recordPlace(it.key, it.name, connected = true) }
        }
    }

    fun askWhere(on: Boolean) = save { setAskWhere(on) }
    fun forgetPlace(key: String) = save { forgetPlace(key) }

    fun lock(target: Target) = save { lock(target) }
    fun rename(key: String, alias: String) = save { setAlias(key, alias) }
    fun favorite(key: String, name: String, on: Boolean) = save { setFavorite(key, name, on) }
    fun smoothing(on: Boolean) = save { setSmoothing(on) }
    fun alpha(value: Float) = save { setAlpha(value) }
    fun showRaw(on: Boolean) = save { setShowRaw(on) }
    fun sound(on: Boolean) = save { setSound(on) }
    fun haptics(on: Boolean) = save { setHaptics(on) }
    fun background(mode: BackgroundMode) {
        save { setBackground(mode) }
        RefreshWorker.schedule(getApplication(), mode == BackgroundMode.LIGHT)
    }

    private fun save(block: suspend PrefsStore.() -> Unit) {
        viewModelScope.launch { store.block() }
    }
}
