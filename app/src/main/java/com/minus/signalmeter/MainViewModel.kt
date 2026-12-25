package com.minus.signalmeter

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.minus.signalmeter.data.PrefsStore
import com.minus.signalmeter.data.SignalRepository
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.feedback.Feedback
import com.minus.signalmeter.feedback.FeedbackInput
import com.minus.signalmeter.widget.RefreshWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store: PrefsStore = app.signalApp.store
    val repository: SignalRepository = app.signalApp.repository
    private val feedback = Feedback(app)
    private var feedbackJob: Job? = null

    /** Called when the app comes on screen: radios and feedback only ever run in that window. */
    fun onStart() {
        repository.startWatching()
        feedbackJob = viewModelScope.launch {
            feedback.run {
                val prefs = repository.prefs.value
                FeedbackInput(repository.meter.value.level, prefs?.sound == true, prefs?.haptics == true)
            }
        }
    }

    fun onStop() {
        feedbackJob?.cancel()
        repository.syncWidgets()
        repository.stopWatching()
    }

    fun lock(target: Target) = save { lock(target) }
    fun rename(key: String, alias: String) = save { setAlias(key, alias) }
    fun favorite(key: String, name: String, on: Boolean) = save { setFavorite(key, name, on) }
    fun smoothing(on: Boolean) = save { setSmoothing(on) }
    fun alpha(value: Float) = save { setAlpha(value) }
    fun showRaw(on: Boolean) = save { setShowRaw(on) }
    fun sound(on: Boolean) = save { setSound(on) }
    fun haptics(on: Boolean) = save { setHaptics(on) }
    fun periodic(on: Boolean) {
        save { setPeriodicRefresh(on) }
        RefreshWorker.schedule(getApplication(), on)
    }

    private fun save(block: suspend PrefsStore.() -> Unit) {
        viewModelScope.launch { store.block() }
    }
}
