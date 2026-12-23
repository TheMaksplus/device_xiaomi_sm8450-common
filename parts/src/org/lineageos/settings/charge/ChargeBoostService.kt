/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log

/** Re-applies wired fast charge boost and synchronizes game/manual bypass charging. */
class ChargeBoostService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val applyAll = Runnable {
        ChargeBoostUtils.nudgeAuthentication(this)
        ChargeBoostUtils.applyBoost(this)
        ChargeBoostUtils.reapplyEffectiveBypass(this)
    }

    private val gameBypassObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            syncGameBypass()
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    ChargeBoostUtils.reapplyEffectiveBypass(this@ChargeBoostService)
                    scheduleApply()
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    handler.removeCallbacks(applyAll)
                    ChargeBoostUtils.resetManualBypassIfActive(this@ChargeBoostService)
                }
                Intent.ACTION_BATTERY_CHANGED -> checkTemperature(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        val sticky = registerReceiver(receiver, filter)
        if (sticky != null) {
            checkTemperature(sticky)
            if (sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) > 0) {
                scheduleApply()
            }
        }
        try {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(ChargeBoostUtils.KEY_GAME_BYPASS_ACTIVE),
                false,
                gameBypassObserver,
                UserHandle.USER_ALL
            )
            syncGameBypass()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register game bypass observer: ${e.message}")
        }
    }

    private fun syncGameBypass() {
        try {
            val active = Settings.System.getIntForUser(
                contentResolver,
                ChargeBoostUtils.KEY_GAME_BYPASS_ACTIVE,
                0,
                UserHandle.USER_CURRENT
            ) == 1
            ChargeBoostUtils.setGameBypassEnabled(this, active)
        } catch (e: Exception) {
            Log.w(TAG, "syncGameBypass failed: ${e.message}")
        }
    }

    private fun scheduleApply() {
        handler.removeCallbacks(applyAll)
        APPLY_DELAYS_MS.forEach { handler.postDelayed(applyAll, it) }
    }

    private fun checkTemperature(status: Intent) {
        val temp = status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        var hot = ChargeBoostUtils.hot
        if (!hot && temp >= ChargeBoostUtils.TEMP_HOT) {
            hot = true
        } else if (hot && temp <= ChargeBoostUtils.TEMP_RESUME) {
            hot = false
        }
        if (hot != ChargeBoostUtils.hot) {
            ChargeBoostUtils.hot = hot
            Log.i(TAG, "Battery at ${temp / 10f}C, boost ${if (hot) "held off" else "resumed"}")
            ChargeBoostUtils.applyBoost(this)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(applyAll)
        try {
            contentResolver.unregisterContentObserver(gameBypassObserver)
        } catch (_: Exception) {
        }
        unregisterReceiver(receiver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "ChargeBoostService"
        private val APPLY_DELAYS_MS = longArrayOf(2000, 5000, 12000)
    }
}
