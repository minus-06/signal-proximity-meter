package com.minus.signalmeter.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "signal",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

data class Target(val key: String, val name: String) {
    val type: SignalType get() = typeOf(key)
}

fun typeOf(key: String): SignalType = when {
    key.startsWith("wifi:") -> SignalType.WIFI
    key.startsWith("cell:") -> SignalType.CELL
    else -> SignalType.BLE
}

/** Last reading shown on the widgets. [dbm] is null when the device could not be found. */
data class WidgetReading(val dbm: Int?, val trend: Trend, val atMillis: Long)

data class Prefs(
    val target: Target? = null,
    val aliases: Map<String, String> = emptyMap(),
    /** Favourite device key to the name it had when it was starred. */
    val favorites: Map<String, String> = emptyMap(),
    val smoothing: Boolean = true,
    val alpha: Float = 0.25f,
    val showRaw: Boolean = false,
    val sound: Boolean = false,
    val haptics: Boolean = false,
    val periodicRefresh: Boolean = false,
    val reading: WidgetReading? = null,
) {
    /** The widget reading on the shared zone scale. */
    val readingLevel: Int? get() = reading?.dbm?.let { target?.type?.level(it) }
    val targetLabel: String? get() = target?.let { aliases[it.key] ?: it.name }
}

class PrefsStore(private val context: Context) {
    val prefs: Flow<Prefs> = context.dataStore.data.map(::read)

    private fun read(p: Preferences): Prefs {
        val strings = p.asMap().mapNotNull { (k, v) -> (v as? String)?.let { k.name to it } }
        fun withPrefix(prefix: String) = strings
            .filter { it.first.startsWith(prefix) }
            .associate { it.first.removePrefix(prefix) to it.second }
        return Prefs(
            target = p[TARGET_KEY]?.let { Target(it, p[TARGET_NAME] ?: it) },
            aliases = withPrefix(ALIAS),
            favorites = withPrefix(FAVORITE),
            smoothing = p[SMOOTHING] ?: true,
            alpha = p[ALPHA] ?: 0.25f,
            showRaw = p[SHOW_RAW] ?: false,
            sound = p[SOUND] ?: false,
            haptics = p[HAPTICS] ?: false,
            periodicRefresh = p[PERIODIC] ?: false,
            reading = p[READING_AT]?.let { at ->
                WidgetReading(
                    dbm = p[READING_DBM],
                    trend = Trend.entries.firstOrNull { it.name == p[READING_TREND] } ?: Trend.STEADY,
                    atMillis = at,
                )
            },
        )
    }

    suspend fun lock(target: Target?) {
        context.dataStore.edit {
            if (target == null) {
                it.remove(TARGET_KEY)
                it.remove(TARGET_NAME)
            } else {
                it[TARGET_KEY] = target.key
                it[TARGET_NAME] = target.name
            }
            // The stored reading belongs to the previous device.
            it.remove(READING_AT)
            it.remove(READING_DBM)
            it.remove(READING_TREND)
        }
    }

    suspend fun setAlias(key: String, alias: String) {
        context.dataStore.edit {
            val pref = stringPreferencesKey(ALIAS + key)
            if (alias.isBlank()) it.remove(pref) else it[pref] = alias.trim()
        }
    }

    suspend fun setFavorite(key: String, name: String, favorite: Boolean) {
        context.dataStore.edit {
            val pref = stringPreferencesKey(FAVORITE + key)
            if (favorite) it[pref] = name else it.remove(pref)
        }
    }

    suspend fun saveReading(targetKey: String, reading: WidgetReading) {
        context.dataStore.edit {
            // The target may have changed while the measurement was running.
            if (it[TARGET_KEY] != targetKey) return@edit
            it[READING_AT] = reading.atMillis
            it[READING_TREND] = reading.trend.name
            if (reading.dbm == null) it.remove(READING_DBM) else it[READING_DBM] = reading.dbm
        }
    }

    suspend fun setSmoothing(on: Boolean) = set(SMOOTHING, on)
    suspend fun setAlpha(alpha: Float) = set(ALPHA, alpha)
    suspend fun setShowRaw(on: Boolean) = set(SHOW_RAW, on)
    suspend fun setSound(on: Boolean) = set(SOUND, on)
    suspend fun setHaptics(on: Boolean) = set(HAPTICS, on)
    suspend fun setPeriodicRefresh(on: Boolean) = set(PERIODIC, on)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    private companion object {
        const val ALIAS = "alias:"
        const val FAVORITE = "favorite:"
        val TARGET_KEY = stringPreferencesKey("target_key")
        val TARGET_NAME = stringPreferencesKey("target_name")
        val SMOOTHING = booleanPreferencesKey("smoothing")
        val ALPHA = floatPreferencesKey("alpha")
        val SHOW_RAW = booleanPreferencesKey("show_raw")
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val PERIODIC = booleanPreferencesKey("periodic")
        val READING_DBM = intPreferencesKey("reading_dbm")
        val READING_TREND = stringPreferencesKey("reading_trend")
        val READING_AT = longPreferencesKey("reading_at")
    }
}
