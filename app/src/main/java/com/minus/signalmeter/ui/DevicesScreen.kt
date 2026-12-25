package com.minus.signalmeter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.RadioStatus
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.SignalType
import com.minus.signalmeter.data.Target
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent
import com.minus.signalmeter.data.typeOf

/** A list row; [dbm] is null for a favourite that is not in range. */
data class DeviceRow(
    val key: String,
    val type: SignalType,
    val title: String,
    val originalName: String,
    val detail: String,
    val dbm: Int?,
    val favorite: Boolean,
)

enum class DeviceFilter(val label: String) { ALL("All"), BLE("BLE"), WIFI("Wi-Fi"), CELL("Mobile"), FAVORITES("Favorites") }

/** Keeps the scanner's strongest-first order; favourites out of range go last. */
fun deviceRows(devices: List<ScannedDevice>, prefs: Prefs, filter: DeviceFilter, query: String): List<DeviceRow> {
    val nearby = devices.map {
        val original = it.name ?: if (it.type == SignalType.WIFI) "Hidden network" else it.detail
        DeviceRow(
            key = it.key,
            type = it.type,
            title = prefs.aliases[it.key] ?: original,
            originalName = original,
            detail = if (original == it.detail) "No name shared" else it.detail,
            dbm = it.dbm,
            favorite = it.key in prefs.favorites,
        )
    }
    val nearbyKeys = nearby.map { it.key }.toSet()
    val away = prefs.favorites.filterKeys { it !in nearbyKeys }.map { (key, name) ->
        DeviceRow(key, typeOf(key), prefs.aliases[key] ?: name, name, "Not in range", null, true)
    }
    val rows = when (filter) {
        DeviceFilter.ALL -> nearby
        DeviceFilter.BLE -> nearby.filter { it.type == SignalType.BLE }
        DeviceFilter.WIFI -> nearby.filter { it.type == SignalType.WIFI }
        DeviceFilter.CELL -> nearby.filter { it.type == SignalType.CELL }
        DeviceFilter.FAVORITES -> nearby.filter { it.favorite } + away
    }
    val q = query.trim()
    return if (q.isEmpty()) {
        rows
    } else {
        rows.filter { row -> listOf(row.title, row.originalName, row.detail).any { it.contains(q, ignoreCase = true) } }
    }
}

@Composable
fun DevicesScreen(
    devices: List<ScannedDevice>,
    prefs: Prefs,
    status: RadioStatus,
    onLock: (Target) -> Unit,
    onFavorite: (key: String, name: String, favorite: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    notices: @Composable () -> Unit = {},
    here: @Composable () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(DeviceFilter.ALL) }
    val rows = deviceRows(devices, prefs, filter, query)

    Column(modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Nearby devices", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
            Text("Tap one to lock it to the meter", style = MaterialTheme.typography.bodyMedium, color = Soft)
            Spacer(Modifier.height(12.dp))
            notices()
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search name or address") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Clear, "Clear search") }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DeviceFilter.entries.forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it.label) })
            }
        }
        if (filter == DeviceFilter.CELL && status.cellReady) {
            Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) { here() }
        }
        if (rows.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    when {
                        query.isNotBlank() -> "Nothing nearby matches \"${query.trim()}\"."
                        filter == DeviceFilter.FAVORITES -> "Tap the star on a device to keep it here."
                        status.bleReady || status.cellReady -> "Listening for devices"
                        else -> "Turn on scanning above to see devices."
                    },
                    color = Soft,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp)) {
                items(rows, key = { it.key }) { row ->
                    DeviceItem(
                        row = row,
                        locked = row.key == prefs.target?.key,
                        onLock = { onLock(Target(row.key, row.originalName)) },
                        onFavorite = { onFavorite(row.key, row.originalName, !row.favorite) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceItem(
    row: DeviceRow,
    locked: Boolean,
    onLock: () -> Unit,
    onFavorite: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (locked) Line else Color.Transparent)
            .clickable(onClickLabel = "Lock to the meter", onClick = onLock)
            .heightIn(min = 68.dp)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(top = 8.dp, bottom = 8.dp, end = 8.dp)) {
            Text(
                row.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.type.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Paper,
                    modifier = Modifier
                        .background(if (locked) Ink else Line, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (locked) "Locked to meter" else row.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = Soft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (row.dbm != null) {
            SignalBars(row.type.level(row.dbm))
            Column(Modifier.padding(start = 10.dp), horizontalAlignment = Alignment.End) {
                Text(
                    "${row.dbm} dBm",
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                )
                Text("${proximityPercent(row.type.level(row.dbm))}%", style = MaterialTheme.typography.bodySmall, color = Soft)
            }
        }
        IconButton(onClick = onFavorite) {
            Icon(
                Icons.Filled.Star,
                if (row.favorite) "Remove ${row.title} from favorites" else "Add ${row.title} to favorites",
                tint = if (row.favorite) Zone.WARM.color else Color(0xFF5B6876),
            )
        }
    }
}

@Composable
private fun SignalBars(level: Int) {
    val zone = Zone.of(level)
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Zone.entries.forEachIndexed { i, _ ->
            Box(
                Modifier
                    .width(5.dp)
                    .height((7 + i * 5).dp)
                    .background(if (i <= zone.ordinal) zone.color else Color(0xFF3B4855), RoundedCornerShape(2.dp)),
            )
        }
    }
}
