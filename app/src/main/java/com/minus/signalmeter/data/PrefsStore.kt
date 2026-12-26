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
import com.minus.signalmeter.DEFAULT_ALPHA
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "signal",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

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
            alpha = p[ALPHA] ?: DEFAULT_ALPHA,
            showRaw = p[SHOW_RAW] ?: false,
            sound = p[SOUND] ?: false,
            haptics = p[HAPTICS] ?: false,
            background = BackgroundMode.entries.firstOrNull { it.name == p[BACKGROUND] }
                // Versions before 1.0.4 stored a single on/off switch.
                ?: if (p[PERIODIC] == true) BackgroundMode.LIGHT else BackgroundMode.OFF,
            rememberPlaces = p[PLACES] ?: false,
            askWhere = p[ASK_WHERE] ?: false,
            places = withPrefix(PLACE).mapNotNull { (key, text) -> DevicePlace.decode(key, text)?.let { key to it } }.toMap(),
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

    /** Keeps the known spot when [place] has none, because an older place still helps. */
    suspend fun savePlace(place: DevicePlace, clearNote: Boolean = false) {
        context.dataStore.edit {
            val pref = stringPreferencesKey(PLACE + place.key)
            val old = it[pref]?.let { text -> DevicePlace.decode(place.key, text) }
            it[pref] = place.copy(seenAt = maxOf(place.seenAt, old?.seenAt ?: 0), spot = place.spot ?: old?.spot, note = old?.note.takeIf { !clearNote })
                .encode()
        }
    }

    suspend fun setNote(key: String, note: String) {
        context.dataStore.edit {
            val pref = stringPreferencesKey(PLACE + key)
            val old = it[pref]?.let { text -> DevicePlace.decode(key, text) } ?: return@edit
            it[pref] = old.copy(note = note.trim().take(80).ifEmpty { null }).encode()
        }
    }

    suspend fun forgetPlace(key: String) {
        context.dataStore.edit { it.remove(stringPreferencesKey(PLACE + key)) }
    }

    suspend fun setAskWhere(on: Boolean) = set(ASK_WHERE, on)
    suspend fun setRememberPlaces(on: Boolean) = set(PLACES, on)
    suspend fun setSmoothing(on: Boolean) = set(SMOOTHING, on)
    suspend fun setAlpha(alpha: Float) = set(ALPHA, alpha)
    suspend fun setShowRaw(on: Boolean) = set(SHOW_RAW, on)
    suspend fun setSound(on: Boolean) = set(SOUND, on)
    suspend fun setHaptics(on: Boolean) = set(HAPTICS, on)
    suspend fun setBackground(mode: BackgroundMode) = set(BACKGROUND, mode.name)

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    private companion object {
        const val ALIAS = "alias:"
        const val FAVORITE = "favorite:"
        const val PLACE = "place:"
        val ASK_WHERE = booleanPreferencesKey("ask_where")
        val PLACES = booleanPreferencesKey("remember_places")
        val TARGET_KEY = stringPreferencesKey("target_key")
        val TARGET_NAME = stringPreferencesKey("target_name")
        val SMOOTHING = booleanPreferencesKey("smoothing")
        val ALPHA = floatPreferencesKey("alpha")
        val SHOW_RAW = booleanPreferencesKey("show_raw")
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val PERIODIC = booleanPreferencesKey("periodic")
        val BACKGROUND = stringPreferencesKey("background")
        val READING_DBM = intPreferencesKey("reading_dbm")
        val READING_TREND = stringPreferencesKey("reading_trend")
        val READING_AT = longPreferencesKey("reading_at")
    }
}
