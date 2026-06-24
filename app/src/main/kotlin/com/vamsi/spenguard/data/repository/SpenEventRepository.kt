package com.vamsi.spenguard.data.repository

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.provider.Settings
import com.google.android.gms.location.*
import com.vamsi.spenguard.data.db.SpenEvent
import com.vamsi.spenguard.data.db.SpenEventDao
import com.vamsi.spenguard.data.prefs.SpenPreferences
import com.vamsi.spenguard.service.GeofenceTransitionReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpenEventRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: SpenEventDao,
    private val prefs: SpenPreferences,
    private val fusedLocation: FusedLocationProviderClient,
    private val geofencing: GeofencingClient
) {
    val allEvents = dao.getAllEvents()
    val recentEvents = dao.getRecentEvents(5)
    val activeEvent = dao.getActiveEvent()

    /**
     * Reads the live S Pen slot state from Samsung's system settings.
     * `pen_magnetic_detected`: 1 = pen in slot, 0 = pen out. Returns null if the
     * key is unavailable (non-Samsung device or different One UI version).
     */
    fun readPenInSlot(): Boolean? {
        val v = Settings.System.getInt(context.contentResolver, KEY_PEN_MAGNETIC, -1)
        return when (v) {
            1 -> true
            0 -> false
            else -> null
        }
    }

    /** Last time the pen was detached, per Samsung's system setting (epoch millis), or null. */
    fun readPenDetachedTime(): Long? {
        val t = Settings.System.getLong(context.contentResolver, KEY_PEN_DETACHED_TIME, -1L)
        return t.takeIf { it > 0 }
    }

    /**
     * Reconciles app state with the real hardware state on startup. Handles the case
     * where the pen was removed (or reinserted) while the app/service was not running —
     * e.g. the pen was already lost before the app was ever installed.
     */
    suspend fun syncCurrentPenState() {
        val inSlot = readPenInSlot() ?: return  // can't tell on this device — leave as-is
        val hasActiveEvent = prefs.activeEventId.first() != null

        if (!inSlot && !hasActiveEvent) {
            // Pen is physically out but we have no record of it — create a no-location event.
            // We deliberately do NOT capture current location: the phone has likely moved
            // since the pen was actually removed, so a fresh GPS fix would be misleading.
            val detachedAt = readPenDetachedTime() ?: System.currentTimeMillis()
            val event = SpenEvent(
                removedAt = detachedAt,
                latitude = null,
                longitude = null,
                address = null,
                isApproximate = true   // location genuinely unknown
            )
            val eventId = dao.insert(event)
            prefs.recordPenRemoved(eventId, null, null)
        } else if (inSlot && hasActiveEvent) {
            // Pen was put back while the app wasn't watching — close out the open event.
            onPenInserted()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun onPenRemoved(): Long {
        val timestamp = System.currentTimeMillis()
        val location = acquireLocation()
        val address = location?.let { geocode(it.latitude, it.longitude) }

        val event = SpenEvent(
            removedAt = timestamp,
            latitude = location?.latitude,
            longitude = location?.longitude,
            address = address,
            isApproximate = location == null
        )

        val eventId = dao.insert(event)
        prefs.recordPenRemoved(eventId, location?.latitude, location?.longitude)

        if (location != null) {
            registerGeofence(eventId, location.latitude, location.longitude)
        }

        pruneOldEvents()
        return eventId
    }

    suspend fun onPenInserted() {
        val eventId = prefs.activeEventId.first() ?: return
        dao.markReturned(eventId, System.currentTimeMillis())
        removeGeofence(eventId)
        prefs.recordPenInserted()
    }

    suspend fun onManualDismiss() {
        val eventId = prefs.activeEventId.first() ?: return
        dao.markDismissed(eventId)
        removeGeofence(eventId)
        prefs.recordPenInserted()
    }

    suspend fun onAlertFired(eventId: Long) {
        dao.markAlertFired(eventId)
    }

    /** Called by BootReceiver to re-arm geofence after phone reboot. */
    @SuppressLint("MissingPermission")
    suspend fun restoreStateAfterBoot() {
        val penIsOut = prefs.penIsOut.first()
        if (!penIsOut) return

        val geofence = prefs.savedGeofence.first() ?: return
        val eventId = prefs.activeEventId.first() ?: return
        registerGeofence(eventId, geofence.lat, geofence.lng)
    }

    @SuppressLint("MissingPermission")
    private suspend fun acquireLocation(): Location? = withContext(Dispatchers.IO) {
        return@withContext try {
            withTimeout(5_000L) {
                fusedLocation.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
            }
        } catch (_: Exception) {
            // GPS timed out or unavailable — fall back to last known
            try {
                fusedLocation.lastLocation.await()
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun geocode(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        return@withContext try {
            val geocoder = Geocoder(context, Locale.getDefault())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                var result: String? = null
                geocoder.getFromLocation(lat, lng, 1) { addresses ->
                    result = addresses.firstOrNull()?.let { formatAddress(it) }
                }
                // Wait briefly for async callback
                kotlinx.coroutines.delay(1_500)
                result
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.let { formatAddress(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatAddress(addr: android.location.Address): String =
        listOfNotNull(
            addr.thoroughfare,
            addr.subLocality ?: addr.locality,
            addr.adminArea
        ).joinToString(", ").ifEmpty {
            addr.getAddressLine(0) ?: "Unknown location"
        }

    @SuppressLint("MissingPermission")
    private suspend fun registerGeofence(eventId: Long, lat: Double, lng: Double) {
        val radius = prefs.alertDistanceMeters.first().toFloat()
        val geofence = Geofence.Builder()
            .setRequestId(eventId.toString())
            .setCircularRegion(lat, lng, radius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_EXIT)
            .setLoiteringDelay(30_000)
            .build()

        val request = GeofencingRequest.Builder()
            .setInitialTrigger(0) // don't fire if already outside at registration time
            .addGeofence(geofence)
            .build()

        val pendingIntent = GeofenceTransitionReceiver.buildPendingIntent(context, eventId)

        try {
            geofencing.addGeofences(request, pendingIntent).await()
        } catch (e: Exception) {
            // Log only — don't crash. Alert will be missing but notification will still show.
        }
    }

    private suspend fun removeGeofence(eventId: Long) {
        try {
            geofencing.removeGeofences(listOf(eventId.toString())).await()
        } catch (_: Exception) { }
    }

    private suspend fun pruneOldEvents() {
        val days = prefs.historyRetentionDays.first()
        val cutoff = System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L
        dao.pruneOlderThan(cutoff)
    }

    companion object {
        // Samsung One UI system settings (verified on SM-S938U1 / Android 16)
        const val KEY_PEN_MAGNETIC = "pen_magnetic_detected"
        const val KEY_PEN_DETACHED_TIME = "pen_detached_time"
    }
}
