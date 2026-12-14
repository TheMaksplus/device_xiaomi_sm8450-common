/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.rgbled

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder

class RgbLedService : Service() {

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> RgbLedManager.onScreenStateChanged(true)
                Intent.ACTION_SCREEN_OFF -> RgbLedManager.onScreenStateChanged(false)
                Intent.ACTION_BATTERY_CHANGED -> RgbLedManager.onBatteryChanged(intent)
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> RgbLedManager.onDndChanged()
                RgbLedManager.ACTION_TRIGGER_FLASH -> RgbLedManager.onTriggerSliderOpened()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!RgbLedUtils.isSupported()) {
            stopSelf()
            return
        }
        RgbLedManager.initState(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(RgbLedManager.ACTION_TRIGGER_FLASH)
        }
        val stickyBattery = registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        registered = true
        if (stickyBattery != null) {
            RgbLedManager.onBatteryChanged(stickyBattery)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        if (registered) {
            runCatching { unregisterReceiver(receiver) }
            registered = false
        }
        RgbLedUtils.turnOff()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
