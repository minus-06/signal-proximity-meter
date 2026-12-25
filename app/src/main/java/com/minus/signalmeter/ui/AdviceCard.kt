package com.minus.signalmeter.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.LineAdvice
import com.minus.signalmeter.data.Zone

@Composable
fun AdviceCard(advice: LineAdvice, onCompare: () -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(16.dp),
        border = if (advice.better) BorderStroke(2.dp, Zone.RIGHT_HERE.color) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
            Text(advice.title, style = MaterialTheme.typography.titleLarge)
            Text(advice.detail, style = MaterialTheme.typography.bodyMedium, color = Soft)
            TextButton(onClick = onCompare, contentPadding = PaddingValues(0.dp)) { Text("Compare operators near me") }
        }
    }
}
