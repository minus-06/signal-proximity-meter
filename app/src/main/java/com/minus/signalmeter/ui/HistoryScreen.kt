package com.minus.signalmeter.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.BackgroundMode
import com.minus.signalmeter.data.ConnectionEntry
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.mbpsText
import com.minus.signalmeter.data.proximityPercent

@Composable
fun HistoryScreen(
    entries: List<ConnectionEntry>,
    mode: BackgroundMode,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis(),
    lastPlaces: @Composable () -> Unit = {},
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp)) {
        item { lastPlaces() }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Connection history", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                if (entries.isNotEmpty()) TextButton(onClick = { confirming = true }) { Text("Clear") }
            }
            Text(
                if (mode == BackgroundMode.LIVE) {
                    "Saved on this phone only."
                } else {
                    "Saved on this phone only, and only while the app is open. To record all day, choose Always on in Settings."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Soft,
            )
            Spacer(Modifier.height(12.dp))
            if (entries.isEmpty()) Text("Your Wi-Fi, mobile and Bluetooth connections will appear here.", color = Soft)
        }
        items(entries) {
            HistoryRow(it, now)
            HorizontalDivider()
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Clear history?") },
            text = { Text("This removes every connection and speed result in the list below. Last places stay. You can't undo it.") },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onClear()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun HistoryRow(entry: ConnectionEntry, now: Long) {
    val context = LocalContext.current
    val live = entry.isNow(now)
    val flags = DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL
    val time = if (live) {
        "Since ${DateUtils.formatDateTime(context, entry.start, flags)}"
    } else {
        DateUtils.formatDateRange(context, entry.start, entry.end, flags)
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.label,
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (live) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Now",
                        style = MaterialTheme.typography.labelMedium,
                        color = Ink,
                        modifier = Modifier
                            .background(Zone.RIGHT_HERE.color, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Soft)
        }
        Column(horizontalAlignment = Alignment.End) {
            if (entry.downloadMbps != null) {
                Text("${mbpsText(entry.downloadMbps)} Mbps", style = MaterialTheme.typography.titleMedium)
            }
            if (entry.dbm != null) {
                Text(
                    "${entry.dbm} dBm, ${proximityPercent(entry.type.level(entry.dbm))}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Soft,
                )
            }
        }
    }
}
