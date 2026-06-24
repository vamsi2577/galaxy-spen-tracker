package com.vamsi.spenguard.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives Samsung One UI broadcasts for S Pen slot insert/remove events.
 * Registered both statically (manifest) and dynamically (inside SpenMonitorService).
 * The static registration catches events when the service isn't running yet.
 */
class SpenBroadcastReceiver(
    private val onRemoved: (() -> Unit)? = null,
    private val onInserted: (() -> Unit)? = null
) : BroadcastReceiver() {

    constructor() : this(null, null)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            in REMOVED_ACTIONS -> {
                onRemoved?.invoke()
                    ?: SpenMonitorService.notifyPenRemoved(context)
            }
            in INSERTED_ACTIONS -> {
                onInserted?.invoke()
                    ?: SpenMonitorService.notifyPenInserted(context)
            }
        }
    }

    companion object {
        // All known Samsung broadcast variants — covers One UI 5 / 6 / 7
        val REMOVED_ACTIONS = setOf(
            "com.samsung.android.sdk.pen.action.SPEN_REMOVED",
            "com.samsung.android.action.SPEN_EJECTED",
            "android.intent.action.ACTION_SPEN_REMOVED"
        )
        val INSERTED_ACTIONS = setOf(
            "com.samsung.android.sdk.pen.action.SPEN_INSERT",
            "com.samsung.android.action.SPEN_INSERTED",
            "android.intent.action.ACTION_SPEN_INSERTED"
        )

        fun allActions() = REMOVED_ACTIONS + INSERTED_ACTIONS
    }
}
