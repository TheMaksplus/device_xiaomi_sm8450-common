/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.gamekey

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.lineageos.settings.charge.ChargeBoostUtils
import org.lineageos.settings.rgbled.RgbLedManager

class GameKeyActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE_BYPASS_CHARGE -> {
                if (ChargeBoostUtils.isBypassSupported()) {
                    ChargeBoostUtils.setBypassEnabled(!ChargeBoostUtils.isBypassEnabled(), context)
                }
            }
            ACTION_SET_BYPASS_CHARGE -> {
                if (ChargeBoostUtils.isBypassSupported()) {
                    val enable = intent.getBooleanExtra(EXTRA_ENABLE, false)
                    ChargeBoostUtils.setBypassEnabled(enable, context)
                }
            }
            RgbLedManager.ACTION_TRIGGER_FLASH -> {
                RgbLedManager.onTriggerSliderOpened()
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_BYPASS_CHARGE =
            "org.lineageos.settings.ACTION_TOGGLE_BYPASS_CHARGE"
        const val ACTION_SET_BYPASS_CHARGE =
            "org.lineageos.settings.ACTION_SET_BYPASS_CHARGE"
        const val EXTRA_ENABLE = "enable"
    }
}
