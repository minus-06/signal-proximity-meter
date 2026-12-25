package com.minus.signalmeter

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import com.minus.signalmeter.ui.SignalTheme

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
