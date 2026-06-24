package com.vamsi.spenguard.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.vamsi.spenguard.data.repository.SpenEventRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class GeofenceTransitionReceiver : BroadcastReceiver() {

    @Inject lateinit var repository: SpenEventRepository
    @Inject lateinit var notificationHelper: NotificationHelper

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) return
        if (event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_EXIT) return

        val triggeredIds = event.triggeringGeofences?.map { it.requestId } ?: return

        scope.launch {
            triggeredIds.forEach { idStr ->
                val eventId = idStr.toLongOrNull() ?: return@forEach
                repository.onAlertFired(eventId)

                val activeEvent = repository.activeEvent.first()
                notificationHelper.showDistanceAlert(
                    address = activeEvent?.address,
                    distanceMeters = 50 // approximate — exact distance requires math on coordinates
                )
            }
        }
    }

    companion object {
        private const val REQUEST_CODE = 9001

        fun buildPendingIntent(context: Context, eventId: Long): PendingIntent {
            val intent = Intent(context, GeofenceTransitionReceiver::class.java).apply {
                putExtra("event_id", eventId)
            }
            return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
        }
    }
}
