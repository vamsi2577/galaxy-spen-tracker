package com.vamsi.spenguard.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spen_prefs")

@Singleton
class SpenPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ALERT_DISTANCE = intPreferencesKey("alert_distance_meters")
        val ALERT_SOUND = booleanPreferencesKey("alert_sound_enabled")
        val ALERT_VIBRATE = booleanPreferencesKey("alert_vibrate_enabled")
        val PERSISTENT_NOTIF = booleanPreferencesKey("persistent_notification")
        val HISTORY_DAYS = intPreferencesKey("history_retention_days")
        val ACTIVE_EVENT_ID = longPreferencesKey("active_event_id")
        val GEOFENCE_LAT = doublePreferencesKey("geofence_lat")
        val GEOFENCE_LNG = doublePreferencesKey("geofence_lng")
        val PEN_IS_OUT = booleanPreferencesKey("pen_is_out")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    private val data = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    val alertDistanceMeters: Flow<Int> = data.map { it[Keys.ALERT_DISTANCE] ?: 50 }
    val alertSoundEnabled: Flow<Boolean> = data.map { it[Keys.ALERT_SOUND] ?: true }
    val alertVibrateEnabled: Flow<Boolean> = data.map { it[Keys.ALERT_VIBRATE] ?: true }
    val persistentNotification: Flow<Boolean> = data.map { it[Keys.PERSISTENT_NOTIF] ?: true }
    val historyRetentionDays: Flow<Int> = data.map { it[Keys.HISTORY_DAYS] ?: 30 }
    val penIsOut: Flow<Boolean> = data.map { it[Keys.PEN_IS_OUT] ?: false }
    val onboardingDone: Flow<Boolean> = data.map { it[Keys.ONBOARDING_DONE] ?: false }

    val activeEventId: Flow<Long?> = data.map { prefs ->
        prefs[Keys.ACTIVE_EVENT_ID]?.takeIf { it != -1L }
    }

    data class GeofenceCoords(val lat: Double, val lng: Double)

    val savedGeofence: Flow<GeofenceCoords?> = data.map { prefs ->
        val lat = prefs[Keys.GEOFENCE_LAT]
        val lng = prefs[Keys.GEOFENCE_LNG]
        if (lat != null && lng != null) GeofenceCoords(lat, lng) else null
    }

    suspend fun setAlertDistance(meters: Int) = edit { it[Keys.ALERT_DISTANCE] = meters }
    suspend fun setAlertSound(enabled: Boolean) = edit { it[Keys.ALERT_SOUND] = enabled }
    suspend fun setAlertVibrate(enabled: Boolean) = edit { it[Keys.ALERT_VIBRATE] = enabled }
    suspend fun setPersistentNotification(enabled: Boolean) = edit { it[Keys.PERSISTENT_NOTIF] = enabled }
    suspend fun setHistoryDays(days: Int) = edit { it[Keys.HISTORY_DAYS] = days }
    suspend fun setOnboardingDone() = edit { it[Keys.ONBOARDING_DONE] = true }

    suspend fun recordPenRemoved(eventId: Long, lat: Double?, lng: Double?) = edit {
        it[Keys.ACTIVE_EVENT_ID] = eventId
        it[Keys.PEN_IS_OUT] = true
        if (lat != null && lng != null) {
            it[Keys.GEOFENCE_LAT] = lat
            it[Keys.GEOFENCE_LNG] = lng
        }
    }

    suspend fun recordPenInserted() = edit {
        it[Keys.ACTIVE_EVENT_ID] = -1L
        it[Keys.PEN_IS_OUT] = false
        it.remove(Keys.GEOFENCE_LAT)
        it.remove(Keys.GEOFENCE_LNG)
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
