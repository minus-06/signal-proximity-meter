package com.minus.signalmeter.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.Prefs
import com.minus.signalmeter.data.RadioStatus
import com.minus.signalmeter.data.ScannedDevice
import com.minus.signalmeter.data.Target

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
    initialFilter: DeviceFilter = DeviceFilter.ALL,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(initialFilter) }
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
            val (connected, others) = rows.partition { it.link != Link.NONE }
            fun LazyListScope.section(title: String, section: List<DeviceRow>) {
                if (connected.isNotEmpty() && section.isNotEmpty()) item(key = title) { SectionTitle(title) }
                items(section, key = { it.key }) { row ->
                    DeviceItem(
                        row = row,
                        locked = row.key == prefs.target?.key,
                        onLock = { onLock(Target(row.key, row.originalName)) },
                        onFavorite = { onFavorite(row.key, row.originalName, !row.favorite) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp)) {
                section("Connected to this phone", connected)
                section("Nearby", others)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = Soft,
        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}
