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
    const val KEY_SLIDER_ACTION = "ingres_gk_slider_action"
    const val KEY_LEFT_APP = "ingres_gk_left_app"
    const val KEY_RIGHT_APP = "ingres_gk_right_app"
    const val KEY_CUSTOM_GAMES = "ingres_gk_custom_games"

    const val ACTION_NONE = "NONE"
    const val ACTION_TORCH = "TORCH"
    const val ACTION_WALLET = "WALLET"
    const val ACTION_CAMERA = "CAMERA"
    const val ACTION_SCREENSHOT = "SCREENSHOT"
    const val ACTION_MEDIA_PLAY_PAUSE = "MEDIA_PLAY_PAUSE"
    const val ACTION_MEDIA_NEXT = "MEDIA_NEXT"
    const val ACTION_MEDIA_PREV = "MEDIA_PREV"
    const val ACTION_MUTE_TOGGLE = "MUTE_TOGGLE"
    const val ACTION_DND_TOGGLE = "DND_TOGGLE"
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
        ACTION_MUTE_TOGGLE,
        ACTION_DND_TOGGLE,
        ACTION_BYPASS_CHARGE,
        ACTION_LAUNCH_GAMESPACE,
        ACTION_LAUNCH_APP,
    )

    val SLIDER_ACTIONS = listOf(
        ACTION_NONE,
        ACTION_LAUNCH_GAMESPACE,
    )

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

    fun getCustomGames(context: Context): Set<String> {
        val raw = Settings.System.getString(context.contentResolver, KEY_CUSTOM_GAMES) ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun setCustomGames(context: Context, packages: Set<String>) {
        Settings.System.putString(
            context.contentResolver,
            KEY_CUSTOM_GAMES,
            packages.sorted().joinToString(","),
        )
    }
}
