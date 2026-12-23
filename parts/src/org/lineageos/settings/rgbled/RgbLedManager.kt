/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.rgbled

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log

object RgbLedManager {
    private const val TAG = "RgbLedManager"

    const val ACTION_TRIGGER_FLASH = "org.lineageos.settings.ACTION_TRIGGER_SLIDER_OPEN"

    private const val STATE_OFF = 0
    private const val STATE_SOLID = 1
    private const val STATE_BREATH = 2

    private val handler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var screenOn = true
    private var isCharging = false
    private var batteryFull = false
    private var batteryLevel = 50
    private var inCall = false
    private var previewColor: Int? = null
    private var previewBreath = true
    private var transientFlashColor: Int? = null

    private val activeNotifs = LinkedHashMap<String, Int>()

    private var lastState = -1
    private var lastColor = -1
    private var lastImax = -1
    private var lastPeriod = -1

    private var pulseWakeLock: PowerManager.WakeLock? = null
    private var pulsePending = false
    private var flashPending = false

    private fun acquireTransientWakeLockLocked(ctx: Context, timeoutMs: Long) {
        try {
            var wl = pulseWakeLock
            if (wl == null) {
                val pm = ctx.getSystemService(PowerManager::class.java) ?: return
                wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "IngresRgbLed:Transient")
                wl.setReferenceCounted(false)
                pulseWakeLock = wl
            }
            wl.acquire(timeoutMs)
        } catch (e: Exception) {
            Log.w(TAG, "acquireTransientWakeLockLocked failed: ${e.message}")
        }
    }

    private fun releaseTransientWakeLockIfIdleLocked() {
        if (!pulsePending && !flashPending) {
            try {
                val wl = pulseWakeLock
                if (wl != null && wl.isHeld) {
                    wl.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "releaseTransientWakeLockIfIdleLocked failed: ${e.message}")
            }
        }
    }

    private val clearPulseRunnable = Runnable {
        synchronized(this) {
            pulsePending = false
            activeNotifs.clear()
            reconcileLocked()
            releaseTransientWakeLockIfIdleLocked()
        }
    }

    private val clearFlashRunnable = Runnable {
        synchronized(this) {
            flashPending = false
            transientFlashColor = null
            reconcileLocked()
            releaseTransientWakeLockIfIdleLocked()
        }
    }

    private val clearPreviewRunnable = Runnable {
        synchronized(this) {
            previewColor = null
            reconcileLocked()
        }
    }

    fun startService(context: Context) {
        if (!RgbLedUtils.isSupported()) return
        appContext = context.applicationContext
        ensureNotificationListenerState(context.applicationContext)
        try {
            context.startService(Intent(context, RgbLedService::class.java))
        } catch (e: Exception) {
            Log.w(TAG, "Could not start RgbLedService: ${e.message}")
        }
    }

    fun ensureNotificationListenerState(context: Context) {
        try {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val cn = ComponentName(context, RgbLedNotificationService::class.java)
            val want = RgbLedPrefs.isEnabled(context) &&
                (RgbLedPrefs.isNotifEnabled(context) || RgbLedPrefs.isCallEnabled(context))
            val granted = nm.isNotificationListenerAccessGranted(cn)
            if (want && !granted) {
                nm.setNotificationListenerAccessGranted(cn, true)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to update notification listener grant: ${e.message}")
        }
    }

    fun initState(context: Context) {
        synchronized(this) {
            appContext = context.applicationContext
            val pm = context.getSystemService(PowerManager::class.java)
            screenOn = pm?.isInteractive ?: true
            reconcileLocked()
        }
    }

    fun onScreenStateChanged(isInteractive: Boolean) {
        synchronized(this) {
            screenOn = isInteractive
            val ctx = appContext
            if (isInteractive && ctx != null && RgbLedPrefs.isOffWhenScreenOn(ctx)) {
                handler.removeCallbacks(clearPulseRunnable)
                pulsePending = false
                activeNotifs.clear()
                releaseTransientWakeLockIfIdleLocked()
            }
            reconcileLocked()
        }
    }

    fun onBatteryChanged(intent: Intent) {
        synchronized(this) {
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            batteryFull = status == BatteryManager.BATTERY_STATUS_FULL
            isCharging = plugged != 0 && (
                status == BatteryManager.BATTERY_STATUS_CHARGING || batteryFull
                )
            if (level >= 0 && scale > 0) {
                batteryLevel = (level * 100) / scale
            }
            reconcileLocked()
        }
    }

    fun onDndChanged() {
        synchronized(this) {
            reconcileLocked()
        }
    }

    fun onCallActive(active: Boolean) {
        synchronized(this) {
            if (inCall == active) return
            inCall = active
            reconcileLocked()
        }
    }

    fun onNotificationArrived(key: String, color: Int) {
        synchronized(this) {
            val ctx = appContext ?: return
            if (!RgbLedPrefs.isEnabled(ctx) || !RgbLedPrefs.isNotifEnabled(ctx)) return
            if (RgbLedPrefs.isOffWhenScreenOn(ctx) && screenOn) return
            if (RgbLedPrefs.isRespectDnd(ctx) && isDndActive(ctx)) return

            activeNotifs.remove(key)
            activeNotifs[key] = color and 0xFFFFFF

            handler.removeCallbacks(clearPulseRunnable)
            if (RgbLedPrefs.getNotifMode(ctx) == RgbLedPrefs.MODE_PULSE) {
                pulsePending = true
                acquireTransientWakeLockLocked(ctx, 2800L)
                handler.postDelayed(clearPulseRunnable, 2200L)
            } else {
                pulsePending = false
                releaseTransientWakeLockIfIdleLocked()
            }
            reconcileLocked()
        }
    }

    fun onNotificationDismissed(key: String) {
        synchronized(this) {
            if (activeNotifs.remove(key) != null) {
                reconcileLocked()
            }
        }
    }

    fun onTriggerSliderOpened() {
        synchronized(this) {
            val ctx = appContext ?: return
            if (!RgbLedPrefs.isEnabled(ctx) || !RgbLedPrefs.isTriggerFlashEnabled(ctx)) return
            transientFlashColor = RgbLedPrefs.getTriggerFlashColor(ctx)
            handler.removeCallbacks(clearFlashRunnable)
            flashPending = true
            acquireTransientWakeLockLocked(ctx, 1100L)
            handler.postDelayed(clearFlashRunnable, 650L)
            reconcileLocked()
        }
    }

    fun triggerPreview(context: Context, color: Int, breath: Boolean = true) {
        synchronized(this) {
            appContext = context.applicationContext
            previewColor = color and 0xFFFFFF
            previewBreath = breath
            lastState = -1
            handler.removeCallbacks(clearPreviewRunnable)
            handler.postDelayed(clearPreviewRunnable, 3500L)
            reconcileLocked()
        }
    }

    fun onSettingsChanged(context: Context) {
        synchronized(this) {
            appContext = context.applicationContext
            ensureNotificationListenerState(context.applicationContext)
            lastState = -1
            reconcileLocked()
        }
    }

    private fun isDndActive(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        val filter = nm.currentInterruptionFilter
        return filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    private fun reconcileLocked() {
        val ctx = appContext ?: return
        if (!RgbLedUtils.isSupported()) return

        val imax = RgbLedPrefs.getBrightness(ctx)

        val pv = previewColor
        if (pv != null) {
            if (previewBreath) {
                applyBreath(pv, imax, 768)
            } else {
                applySolid(pv, imax)
            }
            return
        }

        if (!RgbLedPrefs.isEnabled(ctx)) {
            applyOff()
            return
        }

        if (inCall && RgbLedPrefs.isCallEnabled(ctx)) {
            applyBreath(RgbLedPrefs.getCallColor(ctx), imax, 512)
            return
        }

        val flash = transientFlashColor
        if (flash != null) {
            applySolid(flash, imax)
            return
        }

        val suppressByScreen = RgbLedPrefs.isOffWhenScreenOn(ctx) && screenOn
        val suppressByDnd = RgbLedPrefs.isRespectDnd(ctx) && isDndActive(ctx)
        if (activeNotifs.isNotEmpty() && RgbLedPrefs.isNotifEnabled(ctx) &&
            !suppressByScreen && !suppressByDnd
        ) {
            val latestColor = activeNotifs.values.last()
            val period = if (RgbLedPrefs.getNotifMode(ctx) == RgbLedPrefs.MODE_PULSE) 512 else 1152
            applyBreath(latestColor, imax, period)
            return
        }

        if (isCharging && RgbLedPrefs.isChargingEnabled(ctx) && !batteryFull && batteryLevel < 100) {
            val chgColor = if (RgbLedPrefs.isChargingByLevel(ctx)) {
                when {
                    batteryLevel < 20 -> 0xFF1744 // Red (1-19%)
                    batteryLevel < 80 -> 0xFFD600 // Yellow (20-79%)
                    else -> 0x00E676              // Green (80-99%)
                }
            } else {
                RgbLedPrefs.getChargingColor(ctx)
            }
            applySolid(chgColor, imax)
            return
        }

        applyOff()
    }

    private fun applyOff() {
        if (lastState == STATE_OFF) return
        lastState = STATE_OFF
        lastColor = -1
        lastImax = -1
        lastPeriod = -1
        RgbLedUtils.turnOff()
    }

    private fun applySolid(color: Int, imax: Int) {
        if (lastState == STATE_SOLID && lastColor == color && lastImax == imax) return
        lastState = STATE_SOLID
        lastColor = color
        lastImax = imax
        lastPeriod = -1
        RgbLedUtils.setSolid(color, imax)
    }

    private fun applyBreath(color: Int, imax: Int, periodMs: Int) {
        if (lastState == STATE_BREATH && lastColor == color && lastImax == imax && lastPeriod == periodMs) return
        lastState = STATE_BREATH
        lastColor = color
        lastImax = imax
        lastPeriod = periodMs
        RgbLedUtils.setBreath(color, imax, periodMs)
    }
}
