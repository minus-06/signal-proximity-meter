package com.minus.signalmeter

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.minus.signalmeter.data.PrefsStore
import com.minus.signalmeter.data.SignalRepository
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.feedback.Feedback
import com.minus.signalmeter.feedback.FeedbackInput
import com.minus.signalmeter.ui.AccessNotices
import com.minus.signalmeter.ui.DevicesScreen
import com.minus.signalmeter.ui.HereCard
import com.minus.signalmeter.ui.Ink
import com.minus.signalmeter.ui.MeterScreen
import com.minus.signalmeter.ui.Panel
import com.minus.signalmeter.ui.Paper
import com.minus.signalmeter.ui.SettingsScreen
import com.minus.signalmeter.ui.SignalTheme
import com.minus.signalmeter.widget.CompactWidgetReceiver
import com.minus.signalmeter.widget.RefreshWorker
import com.minus.signalmeter.widget.WideWidgetReceiver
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

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        volumeControlStream = AudioManager.STREAM_MUSIC
        val widgets = AppWidgetManager.getInstance(this)
        setContent {
            SignalTheme {
                App(
                    model = model,
                    canPin = widgets.isRequestPinAppWidgetSupported,
                    onPin = { receiver -> widgets.requestPinAppWidget(ComponentName(this, receiver), null, null) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        model.onStart()
    }

    override fun onStop() {
        model.onStop()
        super.onStop()
    }
}

private enum class Tab(val label: String) { METER("Meter"), DEVICES("Devices"), SETTINGS("Settings") }

@Composable
private fun App(model: MainViewModel, canPin: Boolean, onPin: (Class<*>) -> Unit) {
    val loaded by model.repository.prefs.collectAsStateWithLifecycle()
    val meter by model.repository.meter.collectAsStateWithLifecycle()
    val devices by model.repository.devices.collectAsStateWithLifecycle()
    val status by model.repository.status.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.METER) }
    BackHandler(enabled = tab != Tab.METER) { tab = Tab.METER }

    Scaffold(
        containerColor = Ink,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it },
                        icon = {
                            when (it) {
                                Tab.METER -> Icon(painterResource(R.drawable.ic_meter), null)
                                Tab.DEVICES -> Icon(Icons.Outlined.Search, null)
                                Tab.SETTINGS -> Icon(Icons.Outlined.Settings, null)
                            }
                        },
                        label = { Text(it.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Ink,
                            selectedTextColor = Paper,
                            indicatorColor = Paper,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        val prefs = loaded ?: return@Scaffold
        val inside = Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
        when (tab) {
            Tab.METER -> MeterScreen(
                meter = meter,
                prefs = prefs,
                onRename = { alias -> prefs.target?.let { model.rename(it.key, alias) } },
                onSound = model::sound,
                onHaptics = model::haptics,
                onSmoothing = model::smoothing,
                onPickDevice = { tab = Tab.DEVICES },
                modifier = inside,
            )
            Tab.DEVICES -> DevicesScreen(
                devices = devices,
                prefs = prefs,
                status = status,
                onLock = {
                    model.lock(it)
                    tab = Tab.METER
                },
                onFavorite = model::favorite,
                modifier = inside,
                notices = { AccessNotices(status) },
                here = { HereCard(devices) },
            )
            Tab.SETTINGS -> SettingsScreen(
                prefs = prefs,
                canPin = canPin,
                canRefreshPeriodically = RefreshWorker.supported,
                onSmoothing = model::smoothing,
                onAlpha = model::alpha,
                onShowRaw = model::showRaw,
                onPeriodic = model::periodic,
                onPinCompact = { onPin(CompactWidgetReceiver::class.java) },
                onPinWide = { onPin(WideWidgetReceiver::class.java) },
                modifier = inside,
            )
        }
    }
}
