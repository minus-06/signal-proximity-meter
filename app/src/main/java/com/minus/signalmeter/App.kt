package com.minus.signalmeter

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minus.signalmeter.data.findStatus
import com.minus.signalmeter.data.lineAdvice
import com.minus.signalmeter.feedback.FindSound
import com.minus.signalmeter.ui.AccessNotices
import com.minus.signalmeter.ui.DeviceFilter
import com.minus.signalmeter.ui.DevicesScreen
import com.minus.signalmeter.ui.FindScreen
import com.minus.signalmeter.ui.HereCard
import com.minus.signalmeter.ui.HistoryScreen
import com.minus.signalmeter.ui.Ink
import com.minus.signalmeter.ui.LastPlaces
import com.minus.signalmeter.ui.MeterScreen
import com.minus.signalmeter.ui.Panel
import com.minus.signalmeter.ui.Paper
import com.minus.signalmeter.ui.PlacesSetup
import com.minus.signalmeter.ui.SettingsScreen
import com.minus.signalmeter.ui.rememberPhoneLocation
import com.minus.signalmeter.ui.SpeedBadge
import com.minus.signalmeter.ui.SpeedScreen
import com.minus.signalmeter.widget.CompactWidgetReceiver
import com.minus.signalmeter.widget.RefreshWorker
import com.minus.signalmeter.widget.WideWidgetReceiver

private enum class Tab(val label: String) { METER("Meter"), SPEED("Speed"), DEVICES("Devices"), HISTORY("History"), SETTINGS("Settings") }

@Composable
internal fun App(model: MainViewModel, canPin: Boolean, onPin: (Class<*>) -> Unit) {
    val loaded by model.repository.prefs.collectAsStateWithLifecycle()
    val meter by model.repository.meter.collectAsStateWithLifecycle()
    val devices by model.repository.devices.collectAsStateWithLifecycle()
    val internet by model.repository.internet.collectAsStateWithLifecycle()
    val speed by model.speed.collectAsStateWithLifecycle()
    val status by model.repository.status.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.METER) }
    var deviceFilter by rememberSaveable { mutableStateOf(DeviceFilter.ALL) }
    val history by model.repository.history.collectAsStateWithLifecycle()
    var findKey by rememberSaveable { mutableStateOf<String?>(null) }
    val find by model.find.collectAsStateWithLifecycle()
    BackHandler(enabled = tab != Tab.METER) { if (findKey != null) findKey = null else tab = Tab.METER }

    Scaffold(
        containerColor = Ink,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = {
                            deviceFilter = DeviceFilter.ALL
                            findKey = null
                            tab = it
                        },
                        icon = {
                            when (it) {
                                Tab.METER -> Icon(painterResource(R.drawable.ic_meter), null)
                                Tab.SPEED -> Icon(painterResource(R.drawable.ic_speed), null)
                                Tab.DEVICES -> Icon(Icons.Outlined.Search, null)
                                Tab.HISTORY -> Icon(painterResource(R.drawable.ic_history), null)
                                Tab.SETTINGS -> Icon(Icons.Outlined.Settings, null)
                            }
                        },
                        label = {
                            // Five names only fit side by side at a fixed size.
                            Text(it.label, fontSize = with(LocalDensity.current) { 12.dp.toSp() }, maxLines = 1, softWrap = false)
                        },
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
        // Also runs again after a permission change, because the service needs to know about it.
        val context = LocalContext.current
        LifecycleStartEffect(prefs.background, status.locationPermission) {
            BackgroundService.sync(context, prefs.background)
            onStopOrDispose {}
        }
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
                speedBadge = { SpeedBadge(speed, internet) { tab = Tab.SPEED } },
            )
            Tab.SPEED -> SpeedScreen(
                speed = speed,
                internet = internet,
                advice = lineAdvice(internet, devices, history, System.currentTimeMillis()),
                onStart = model::testSpeed,
                onStop = model::stopSpeedTest,
                onCompare = {
                    deviceFilter = DeviceFilter.CELL
                    tab = Tab.DEVICES
                },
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
                initialFilter = deviceFilter,
            )
            Tab.HISTORY -> {
                val place = findKey?.let(prefs.places::get)
                if (place == null) {
                    HistoryScreen(history, prefs.background, onClear = model::clearHistory, modifier = inside) {
                        LastPlaces(prefs, devices, onFind = { findKey = it.key }) {
                            PlacesSetup(prefs.rememberPlaces, prefs.askWhere, status, model::rememberPlaces, model::askWhere)
                        }
                    }
                } else {
                    DisposableEffect(place.key) {
                        model.find(FindSound(place.key))
                        onDispose { model.find(FindSound()) }
                    }
                    FindScreen(
                        place = place,
                        label = prefs.aliases[place.key] ?: place.name,
                        status = findStatus(place, devices),
                        here = rememberPhoneLocation(),
                        sound = find,
                        onSound = model::find,
                        onForget = {
                            findKey = null
                            model.forgetPlace(place.key)
                        },
                        onBack = { findKey = null },
                        modifier = inside,
                    )
                }
            }
            Tab.SETTINGS -> SettingsScreen(
                prefs = prefs,
                canPin = canPin,
                lightSupported = RefreshWorker.supported,
                onSmoothing = model::smoothing,
                onAlpha = model::alpha,
                onShowRaw = model::showRaw,
                onBackground = model::background,
                onPinCompact = { onPin(CompactWidgetReceiver::class.java) },
                onPinWide = { onPin(WideWidgetReceiver::class.java) },
                modifier = inside,
            )
        }
    }
}
