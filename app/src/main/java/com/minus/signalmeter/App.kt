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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minus.signalmeter.ui.AccessNotices
import com.minus.signalmeter.ui.DevicesScreen
import com.minus.signalmeter.ui.HereCard
import com.minus.signalmeter.ui.Ink
import com.minus.signalmeter.ui.MeterScreen
import com.minus.signalmeter.ui.Panel
import com.minus.signalmeter.ui.Paper
import com.minus.signalmeter.ui.SettingsScreen
import com.minus.signalmeter.ui.SpeedBadge
import com.minus.signalmeter.ui.SpeedScreen
import com.minus.signalmeter.widget.CompactWidgetReceiver
import com.minus.signalmeter.widget.RefreshWorker
import com.minus.signalmeter.widget.WideWidgetReceiver

private enum class Tab(val label: String) { METER("Meter"), SPEED("Speed"), DEVICES("Devices"), SETTINGS("Settings") }

@Composable
internal fun App(model: MainViewModel, canPin: Boolean, onPin: (Class<*>) -> Unit) {
    val loaded by model.repository.prefs.collectAsStateWithLifecycle()
    val meter by model.repository.meter.collectAsStateWithLifecycle()
    val devices by model.repository.devices.collectAsStateWithLifecycle()
    val internet by model.repository.internet.collectAsStateWithLifecycle()
    val speed by model.speed.collectAsStateWithLifecycle()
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
                                Tab.SPEED -> Icon(painterResource(R.drawable.ic_speed), null)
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
                speedBadge = { SpeedBadge(speed, internet) { tab = Tab.SPEED } },
            )
            Tab.SPEED -> SpeedScreen(speed, internet, onStart = model::testSpeed, modifier = inside)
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
