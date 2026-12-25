package com.minus.signalmeter.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.minus.signalmeter.data.BackgroundMode

@Composable
fun BackgroundChoice(mode: BackgroundMode, lightSupported: Boolean, onChange: (BackgroundMode) -> Unit) {
    // Without this permission the service still runs, only its notification stays hidden.
    val askToNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    Text("When the app is closed", style = MaterialTheme.typography.titleLarge)
    Column(Modifier.selectableGroup()) {
        BackgroundMode.entries.filter { it != BackgroundMode.LIGHT || lightSupported }.forEach {
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = it == mode, role = Role.RadioButton) {
                        if (it == BackgroundMode.LIVE && Build.VERSION.SDK_INT >= 33) {
                            askToNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onChange(it)
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = it == mode, onClick = null)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(it.title, style = MaterialTheme.typography.titleMedium)
                    Text(it.detail, style = MaterialTheme.typography.bodyMedium, color = Soft)
                }
            }
        }
    }
    if (mode == BackgroundMode.LIVE) {
        Text(
            "Beep and vibrate still stop when you leave the app. If your phone ends it anyway, allow " +
                "background activity for Signal Meter in the phone's battery settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = Soft,
        )
    }
}
