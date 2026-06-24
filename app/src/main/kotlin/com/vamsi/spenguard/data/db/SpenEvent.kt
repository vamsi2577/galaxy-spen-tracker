package com.vamsi.spenguard.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "spen_events")
data class SpenEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val removedAt: Long,           // epoch millis — stamped at detection, not DB write
    val latitude: Double?,
    val longitude: Double?,
    val address: String?,
    val isApproximate: Boolean = false,   // true when GPS timed out, used last-known
    val alertFired: Boolean = false,      // geofence exit alert was triggered
    val returnedAt: Long? = null,         // null = pen still missing
    val manuallyDismissed: Boolean = false
)
