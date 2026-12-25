package com.minus.signalmeter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.Link
import com.minus.signalmeter.data.Zone
import com.minus.signalmeter.data.proximityPercent

@Composable
internal fun DeviceItem(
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
            .clickable(
                // Nothing to show on the meter while a connected device hides its signal.
                enabled = row.dbm != null || row.link == Link.NONE,
                onClickLabel = "Lock to the meter",
                onClick = onLock,
            )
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
                Chip(row.type.label, Paper, if (locked) Ink else Line)
                if (row.link != Link.NONE) {
                    Spacer(Modifier.width(6.dp))
                    val internet = row.link == Link.INTERNET
                    Chip(row.link.label, if (internet) Ink else Zone.RIGHT_HERE.color, if (internet) Zone.RIGHT_HERE.color else Ink)
                }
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
private fun Chip(text: String, color: Color, fill: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        modifier = Modifier.background(fill, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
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
