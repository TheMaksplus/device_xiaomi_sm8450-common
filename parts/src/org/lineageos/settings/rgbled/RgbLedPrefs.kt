/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.rgbled

import android.content.Context
import android.content.SharedPreferences

object RgbLedPrefs {
    private const val PREF_NAME = "rgb_led_prefs"

    private const val KEY_ENABLED = "enabled"
    private const val KEY_BRIGHTNESS = "brightness"
    private const val KEY_NOTIF_ENABLED = "notif_enabled"
    private const val KEY_NOTIF_MODE = "notif_mode"
    private const val KEY_NOTIF_COLOR = "notif_color"
    private const val KEY_OFF_SCREEN_ON = "off_screen_on"
    private const val KEY_RESPECT_DND = "respect_dnd"
    private const val KEY_CALL_ENABLED = "call_enabled"
    private const val KEY_CALL_COLOR = "call_color"
    private const val KEY_CHARGING_ENABLED = "charging_enabled"
    private const val KEY_CHARGING_BY_LEVEL = "charging_by_level"
    private const val KEY_CHARGING_COLOR = "charging_color"
    private const val KEY_TRIGGER_FLASH_ENABLED = "trigger_flash_enabled"
    private const val KEY_TRIGGER_FLASH_COLOR = "trigger_flash_color"
    private const val KEY_APP_COLORS = "app_colors"

    const val MODE_BREATH = 0
    const val MODE_PULSE = 1

    const val DEFAULT_NOTIF_COLOR = 0x00E5FF
    const val DEFAULT_CALL_COLOR = 0x00E676
    const val DEFAULT_CHARGING_COLOR = 0xFF9500
    const val DEFAULT_TRIGGER_COLOR = 0xFF1744

    val COLOR_PALETTE = intArrayOf(
        0xFF1744, // Red
        0xFF9500, // Orange
        0xFFD600, // Yellow
        0x00E676, // Green
        0x00E5FF, // Cyan
        0x2979FF, // Blue
        0xAA00FF, // Purple
        0xFF4081, // Pink
        0xFFFFFF, // White
    )

    private fun prefs(context: Context): SharedPreferences =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)
    fun setEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, value).apply()
    }

    fun getBrightness(context: Context): Int = prefs(context).getInt(KEY_BRIGHTNESS, 4)
    fun setBrightness(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_BRIGHTNESS, value.coerceIn(0, RgbLedUtils.MAX_IMAX_INDEX)).apply()
    }

    fun isNotifEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_NOTIF_ENABLED, true)
    fun setNotifEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIF_ENABLED, value).apply()
    }

    fun getNotifMode(context: Context): Int = prefs(context).getInt(KEY_NOTIF_MODE, MODE_BREATH)
    fun setNotifMode(context: Context, mode: Int) {
        prefs(context).edit().putInt(KEY_NOTIF_MODE, mode).apply()
    }

    fun getNotifColor(context: Context): Int = prefs(context).getInt(KEY_NOTIF_COLOR, DEFAULT_NOTIF_COLOR)
    fun setNotifColor(context: Context, color: Int) {
        prefs(context).edit().putInt(KEY_NOTIF_COLOR, color and 0xFFFFFF).apply()
    }

    fun isOffWhenScreenOn(context: Context): Boolean = prefs(context).getBoolean(KEY_OFF_SCREEN_ON, true)
    fun setOffWhenScreenOn(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_OFF_SCREEN_ON, value).apply()
    }

    fun isRespectDnd(context: Context): Boolean = prefs(context).getBoolean(KEY_RESPECT_DND, true)
    fun setRespectDnd(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_RESPECT_DND, value).apply()
    }

    fun isCallEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CALL_ENABLED, true)
    fun setCallEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_CALL_ENABLED, value).apply()
    }

    fun getCallColor(context: Context): Int = prefs(context).getInt(KEY_CALL_COLOR, DEFAULT_CALL_COLOR)
    fun setCallColor(context: Context, color: Int) {
        prefs(context).edit().putInt(KEY_CALL_COLOR, color and 0xFFFFFF).apply()
    }

    fun isChargingEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_ENABLED, true)
    fun setChargingEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_CHARGING_ENABLED, value).apply()
    }

    fun isChargingByLevel(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_BY_LEVEL, true)
    fun setChargingByLevel(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_CHARGING_BY_LEVEL, value).apply()
    }

    fun getChargingColor(context: Context): Int = prefs(context).getInt(KEY_CHARGING_COLOR, DEFAULT_CHARGING_COLOR)
    fun setChargingColor(context: Context, color: Int) {
        prefs(context).edit().putInt(KEY_CHARGING_COLOR, color and 0xFFFFFF).apply()
    }

    fun isTriggerFlashEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_TRIGGER_FLASH_ENABLED, true)
    fun setTriggerFlashEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_TRIGGER_FLASH_ENABLED, value).apply()
    }

    fun getTriggerFlashColor(context: Context): Int = prefs(context).getInt(KEY_TRIGGER_FLASH_COLOR, DEFAULT_TRIGGER_COLOR)
    fun setTriggerFlashColor(context: Context, color: Int) {
        prefs(context).edit().putInt(KEY_TRIGGER_FLASH_COLOR, color and 0xFFFFFF).apply()
    }

    fun getAppColors(context: Context): Map<String, Int> {
        val raw = prefs(context).getString(KEY_APP_COLORS, "") ?: ""
        if (raw.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, Int>()
        for (entry in raw.split(";")) {
            val eq = entry.indexOf('=')
            if (eq > 0 && eq < entry.length - 1) {
                val pkg = entry.substring(0, eq)
                val color = entry.substring(eq + 1).toIntOrNull(16)
                if (color != null) result[pkg] = color and 0xFFFFFF
            }
        }
        return result
    }

    fun setAppColor(context: Context, packageName: String, color: Int) {
        val map = LinkedHashMap(getAppColors(context))
        map[packageName] = color and 0xFFFFFF
        saveAppColors(context, map)
    }

    fun removeAppColor(context: Context, packageName: String) {
        val map = LinkedHashMap(getAppColors(context))
        map.remove(packageName)
        saveAppColors(context, map)
    }

    fun getColorForApp(context: Context, packageName: String): Int {
        return getAppColors(context)[packageName] ?: getNotifColor(context)
    }

    private fun saveAppColors(context: Context, map: Map<String, Int>) {
        val encoded = map.entries.joinToString(";") { (k, v) ->
            "$k=${String.format("%06x", v and 0xFFFFFF)}"
        }
        prefs(context).edit().putString(KEY_APP_COLORS, encoded).apply()
    }
}
