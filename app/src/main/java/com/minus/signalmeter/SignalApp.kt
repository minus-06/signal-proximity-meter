package com.minus.signalmeter

import android.app.Application
import android.content.Context
import com.minus.signalmeter.data.PrefsStore
import com.minus.signalmeter.data.SignalRepository

class SignalApp : Application() {
    val store by lazy { PrefsStore(this) }
    val repository by lazy { SignalRepository(this, store) }
}

val Context.signalApp: SignalApp get() = applicationContext as SignalApp
