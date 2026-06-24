package com.vamsi.spenguard.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.input.InputManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.InputDevice
import androidx.core.content.ContextCompat
import com.vamsi.spenguard.data.prefs.SpenPreferences
import com.vamsi.spenguard.data.repository.SpenEventRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@AndroidEntryPoint
class SpenMonitorService : Service() {

    @Inject lateinit var repository: SpenEventRepository
    @Inject lateinit var prefs: SpenPreferences
    @Inject lateinit var notificationHelper: NotificationHelper

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val penIsCurrentlyOut = AtomicBoolean(false)

    // Debounce — ignore duplicate events within 2 seconds
    private val lastEventTime = AtomicLong(0L)

    private lateinit var spenReceiver: SpenBroadcastReceiver

    // Watches Samsung's `pen_magnetic_detected` setting — the most reliable signal,
    // independent of the (device-specific) broadcast actions.
    private val penStateObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            when (repository.readPenInSlot()) {
                false -> handlePenRemoved()
                true -> handlePenInserted()
                null -> { /* setting unreadable — ignore */ }
            }
        }
    }
    private lateinit var inputManager: InputManager
    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            // On some Samsung models, the S Pen registers as a stylus input device when removed from slot
            val device = inputManager.getInputDevice(deviceId) ?: return
            if (device.sources and InputDevice.SOURCE_STYLUS != 0) {
                handlePenRemoved()
            }
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            // S Pen going back into slot deregisters the stylus device
            // We rely on Samsung broadcast for this; this is best-effort fallback
        }

        override fun onInputDeviceChanged(deviceId: Int) {}
    }

    override fun onCreate() {
        super.onCreate()
        notificationHelper.createChannels()

        // Start foreground immediately to satisfy Android's 5-second foreground requirement
        startForeground(
            NotificationHelper.ID_SERVICE,
            notificationHelper.buildMonitoringNotification()
        )

        registerSpenBroadcastReceiver()
        registerInputDeviceListener()
        registerPenStateObserver()

        scope.launch {
            // Reconcile with real hardware state — catches a pen that was removed
            // (or reinserted) while the service wasn't running, including a pen that
            // was already lost before the app was ever installed.
            repository.syncCurrentPenState()

            // Reflect whatever the true current state is in the notification.
            val activeEvent = repository.activeEvent.first()
            if (activeEvent != null) {
                penIsCurrentlyOut.set(true)
                updateNotificationForRemovedPen(
                    address = activeEvent.address,
                    removedAt = activeEvent.removedAt,
                    isApprox = activeEvent.isApproximate
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PEN_REMOVED -> handlePenRemoved()
            ACTION_PEN_INSERTED -> handlePenInserted()
            ACTION_I_HAVE_IT -> handleManualDismiss()
        }
        return START_STICKY  // restart automatically if killed by OS
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(spenReceiver)
        inputManager.unregisterInputDeviceListener(inputDeviceListener)
        contentResolver.unregisterContentObserver(penStateObserver)
        scope.cancel()
    }

    private fun handlePenRemoved() {
        if (!debounce()) return
        if (penIsCurrentlyOut.getAndSet(true)) return  // already tracking a removal

        scope.launch {
            val eventId = repository.onPenRemoved()
            val event = repository.activeEvent.first()
            updateNotificationForRemovedPen(
                address = event?.address,
                removedAt = event?.removedAt ?: System.currentTimeMillis(),
                isApprox = event?.isApproximate ?: false
            )
        }
    }

    private fun handlePenInserted() {
        if (!debounce()) return
        if (!penIsCurrentlyOut.getAndSet(false)) return  // wasn't out

        scope.launch {
            repository.onPenInserted()
            notificationHelper.cancelAlert()
            notificationHelper.updateServiceNotification(
                notificationHelper.buildMonitoringNotification()
            )
        }
    }

    private fun handleManualDismiss() {
        penIsCurrentlyOut.set(false)
        scope.launch {
            repository.onManualDismiss()
            notificationHelper.cancelAlert()
            notificationHelper.updateServiceNotification(
                notificationHelper.buildMonitoringNotification()
            )
        }
    }

    private fun updateNotificationForRemovedPen(address: String?, removedAt: Long, isApprox: Boolean) {
        val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(removedAt))
        notificationHelper.updateServiceNotification(
            notificationHelper.buildPenRemovedNotification(address, timeText, isApprox)
        )
    }

    private fun registerSpenBroadcastReceiver() {
        spenReceiver = SpenBroadcastReceiver(
            onRemoved = { handlePenRemoved() },
            onInserted = { handlePenInserted() }
        )
        val filter = IntentFilter().apply {
            SpenBroadcastReceiver.allActions().forEach { addAction(it) }
        }
        // Android 13+ requires an explicit export flag. The S Pen broadcasts originate
        // from Samsung's framework (a different process), so the receiver must be exported.
        ContextCompat.registerReceiver(
            this,
            spenReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun registerInputDeviceListener() {
        inputManager = getSystemService(InputManager::class.java)
        inputManager.registerInputDeviceListener(inputDeviceListener, null)
    }

    private fun registerPenStateObserver() {
        val uri = Settings.System.getUriFor(SpenEventRepository.KEY_PEN_MAGNETIC)
        contentResolver.registerContentObserver(uri, false, penStateObserver)
    }

    private fun debounce(): Boolean {
        val now = System.currentTimeMillis()
        val last = lastEventTime.get()
        if (now - last < 2_000L) return false
        lastEventTime.set(now)
        return true
    }

    companion object {
        const val ACTION_PEN_REMOVED = "com.vamsi.spenguard.PEN_REMOVED"
        const val ACTION_PEN_INSERTED = "com.vamsi.spenguard.PEN_INSERTED"
        const val ACTION_I_HAVE_IT = "com.vamsi.spenguard.ACTION_FOUND"

        /** Called by static SpenBroadcastReceiver when service may not be running yet. */
        fun notifyPenRemoved(context: Context) {
            val intent = Intent(context, SpenMonitorService::class.java).apply {
                action = ACTION_PEN_REMOVED
            }
            context.startForegroundService(intent)
        }

        fun notifyPenInserted(context: Context) {
            val intent = Intent(context, SpenMonitorService::class.java).apply {
                action = ACTION_PEN_INSERTED
            }
            context.startForegroundService(intent)
        }
    }
}
