/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.gamekey

import android.content.Context
import android.provider.Settings

object GameKeyPrefs {
    const val KEY_ENABLED = "ingres_gk_enabled"
    const val KEY_SCREEN_OFF = "ingres_gk_screen_off"
    const val KEY_LEFT_SINGLE = "ingres_gk_left_single"
    const val KEY_LEFT_LONG = "ingres_gk_left_long"
    const val KEY_RIGHT_SINGLE = "ingres_gk_right_single"
    const val KEY_RIGHT_LONG = "ingres_gk_right_long"
    const val KEY_LEFT_APP = "ingres_gk_left_app"
    const val KEY_RIGHT_APP = "ingres_gk_right_app"
    const val KEY_SLIDER_LEFT_ACTION = "ingres_gk_slider_left_action"
    const val KEY_SLIDER_RIGHT_ACTION = "ingres_gk_slider_right_action"
    const val KEY_SLIDER_LEFT_APP = "ingres_gk_slider_left_app"
    const val KEY_SLIDER_RIGHT_APP = "ingres_gk_slider_right_app"
    const val KEY_SLIDER_LEFT_REVERSE = "ingres_gk_slider_left_reverse"
    const val KEY_SLIDER_RIGHT_REVERSE = "ingres_gk_slider_right_reverse"
    const val KEY_SLIDER_LEFT_SLEEP_ON_CLOSE = "ingres_gk_slider_left_sleep_on_close"
    const val KEY_SLIDER_RIGHT_SLEEP_ON_CLOSE = "ingres_gk_slider_right_sleep_on_close"
    const val KEY_SLIDER_LEFT_MUTE_MODE = "ingres_gk_slider_left_mute_mode"
    const val KEY_SLIDER_RIGHT_MUTE_MODE = "ingres_gk_slider_right_mute_mode"

    const val MUTE_MODE_SILENT = "SILENT"
    const val MUTE_MODE_VIBRATE = "VIBRATE"

    const val ACTION_NONE = "NONE"
    const val ACTION_TORCH = "TORCH"
    const val ACTION_WALLET = "WALLET"
    const val ACTION_CAMERA = "CAMERA"
    const val ACTION_SCREENSHOT = "SCREENSHOT"
    const val ACTION_MEDIA_PLAY_PAUSE = "MEDIA_PLAY_PAUSE"
    const val ACTION_MEDIA_NEXT = "MEDIA_NEXT"
    const val ACTION_MEDIA_PREV = "MEDIA_PREV"
    const val ACTION_VOLUME_UP = "VOLUME_UP"
    const val ACTION_VOLUME_DOWN = "VOLUME_DOWN"
    const val ACTION_MUTE_TOGGLE = "MUTE_TOGGLE"
    const val ACTION_DND_TOGGLE = "DND_TOGGLE"
    const val ACTION_ROTATION_TOGGLE = "ROTATION_TOGGLE"
    const val ACTION_LOCK_SCREEN = "LOCK_SCREEN"
    const val ACTION_BYPASS_CHARGE = "BYPASS_CHARGE"
    const val ACTION_LAUNCH_GAMESPACE = "LAUNCH_GAMESPACE"
    const val ACTION_LAUNCH_APP = "LAUNCH_APP"

    val ALL_TRIGGER_ACTIONS = listOf(
        ACTION_NONE,
        ACTION_TORCH,
        ACTION_WALLET,
        ACTION_CAMERA,
        ACTION_SCREENSHOT,
        ACTION_MEDIA_PLAY_PAUSE,
        ACTION_MEDIA_NEXT,
        ACTION_MEDIA_PREV,
        ACTION_VOLUME_UP,
        ACTION_VOLUME_DOWN,
        ACTION_MUTE_TOGGLE,
        ACTION_DND_TOGGLE,
        ACTION_ROTATION_TOGGLE,
        ACTION_LOCK_SCREEN,
        ACTION_BYPASS_CHARGE,
        ACTION_LAUNCH_GAMESPACE,
        ACTION_LAUNCH_APP,
    )

    val SLIDER_ACTIONS = ALL_TRIGGER_ACTIONS

    @JvmStatic
    fun supportsReverseClose(action: String?): Boolean = when (action) {
        ACTION_TORCH,
        ACTION_WALLET,
        ACTION_CAMERA,
        ACTION_MEDIA_PLAY_PAUSE,
        ACTION_MUTE_TOGGLE,
        ACTION_DND_TOGGLE,
        ACTION_ROTATION_TOGGLE,
        ACTION_BYPASS_CHARGE,
        ACTION_LAUNCH_GAMESPACE,
        ACTION_LAUNCH_APP -> true
        else -> false
    }

    @JvmStatic
    fun isAppLaunchAction(action: String?): Boolean = when (action) {
        ACTION_WALLET,
        ACTION_CAMERA,
        ACTION_LAUNCH_GAMESPACE,
        ACTION_LAUNCH_APP -> true
        else -> false
    }

    fun isEnabled(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, KEY_ENABLED, 1) == 1

    fun setEnabled(context: Context, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, KEY_ENABLED, if (enabled) 1 else 0)
    }

    fun isScreenOffEnabled(context: Context): Boolean =
        Settings.System.getInt(context.contentResolver, KEY_SCREEN_OFF, 0) == 1

    fun setScreenOffEnabled(context: Context, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, KEY_SCREEN_OFF, if (enabled) 1 else 0)
    }

    fun getAction(context: Context, key: String, defaultValue: String): String =
        Settings.System.getString(context.contentResolver, key) ?: defaultValue

    fun setAction(context: Context, key: String, action: String) {
        Settings.System.putString(context.contentResolver, key, action)
    }

    fun getAppPackage(context: Context, key: String): String =
        Settings.System.getString(context.contentResolver, key) ?: ""

    fun setAppPackage(context: Context, key: String, pkg: String) {
        Settings.System.putString(context.contentResolver, key, pkg)
    }

    fun isSliderReverseEnabled(context: Context, key: String): Boolean =
        Settings.System.getInt(context.contentResolver, key, 0) == 1

    fun setSliderReverseEnabled(context: Context, key: String, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, key, if (enabled) 1 else 0)
    }

    fun isSliderSleepOnClose(context: Context, key: String): Boolean =
        Settings.System.getInt(context.contentResolver, key, 0) == 1

    fun setSliderSleepOnClose(context: Context, key: String, enabled: Boolean) {
        Settings.System.putInt(context.contentResolver, key, if (enabled) 1 else 0)
    }

    fun getSliderMuteMode(context: Context, key: String): String =
        Settings.System.getString(context.contentResolver, key) ?: MUTE_MODE_SILENT

    fun setSliderMuteMode(context: Context, key: String, mode: String) {
        Settings.System.putString(context.contentResolver, key, mode)
    }
}
