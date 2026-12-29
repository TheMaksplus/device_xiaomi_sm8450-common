/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.powerprofile

import android.content.ComponentName
import android.content.Context
import android.os.IBinder
import android.os.ServiceManager
import android.os.UserHandle
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.Log
import androidx.annotation.StringRes
import google.hardware.power.extension.pixel.IPowerExt
import org.lineageos.settings.R
import org.lineageos.settings.thermal.ThermalUtils

enum class PowerProfile(
    val id: Int,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
    @StringRes val detailRes: Int,
) {
    BALANCED(
        id = 0,
        titleRes = R.string.power_profile_balanced_title,
        summaryRes = R.string.power_profile_balanced_summary,
        detailRes = R.string.power_profile_balanced_detail,
    ),
    EFFICIENCY(
        id = 1,
        titleRes = R.string.power_profile_efficiency_title,
        summaryRes = R.string.power_profile_efficiency_summary,
        detailRes = R.string.power_profile_efficiency_detail,
    ),
    PERFORMANCE(
        id = 2,
        titleRes = R.string.power_profile_performance_title,
        summaryRes = R.string.power_profile_performance_summary,
        detailRes = R.string.power_profile_performance_detail,
    );

    fun next(): PowerProfile = when (this) {
        BALANCED -> EFFICIENCY
        EFFICIENCY -> PERFORMANCE
        PERFORMANCE -> BALANCED
    }

    companion object {
        fun fromId(id: Int): PowerProfile = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

object PowerProfileUtils {
    private const val TAG = "IngresPowerProfile"
    private const val SETTING_KEY = "ingres_power_profile"
    private const val POWER_SERVICE = "android.hardware.power.IPower/default"
    private const val HINT_EFFICIENCY = "POWER_PROFILE_EFFICIENCY"
    private const val HINT_PERFORMANCE = "POWER_PROFILE_PERFORMANCE"

    @Volatile
    private var cachedExt: IPowerExt? = null

    fun getProfile(context: Context): PowerProfile {
        val raw = Settings.System.getIntForUser(
            context.contentResolver,
            SETTING_KEY,
            PowerProfile.BALANCED.id,
            UserHandle.USER_CURRENT,
        )
        return PowerProfile.fromId(raw)
    }

    fun setProfile(context: Context, profile: PowerProfile) {
        Settings.System.putIntForUser(
            context.contentResolver,
            SETTING_KEY,
            profile.id,
            UserHandle.USER_CURRENT,
        )
        applyProfile(context, profile)
        requestTileUpdate(context)
    }

    fun cycleProfile(context: Context): PowerProfile {
        val next = getProfile(context).next()
        setProfile(context, next)
        return next
    }

    fun restore(context: Context) {
        applyProfile(context, getProfile(context))
    }

    fun getSummary(context: Context): String = context.getString(getProfile(context).titleRes)

    fun isPerformanceActive(context: Context): Boolean =
        getProfile(context) == PowerProfile.PERFORMANCE

    private fun getPowerExt(): IPowerExt? {
        cachedExt?.let { ext ->
            if (ext.asBinder().isBinderAlive) return ext
        }
        return runCatching {
            val binder: IBinder = ServiceManager.waitForDeclaredService(POWER_SERVICE) ?: return null
            val extBinder: IBinder = binder.extension ?: return null
            IPowerExt.Stub.asInterface(extBinder)?.also { cachedExt = it }
        }.onFailure {
            Log.w(TAG, "Failed to bind IPowerExt: ${it.message}")
        }.getOrNull()
    }

    private fun applyProfile(context: Context, profile: PowerProfile) {
        val ext = getPowerExt()
        if (ext != null) {
            runCatching {
                when (profile) {
                    PowerProfile.BALANCED -> {
                        ext.setMode(HINT_EFFICIENCY, false)
                        ext.setMode(HINT_PERFORMANCE, false)
                    }
                    PowerProfile.EFFICIENCY -> {
                        ext.setMode(HINT_PERFORMANCE, false)
                        ext.setMode(HINT_EFFICIENCY, true)
                    }
                    PowerProfile.PERFORMANCE -> {
                        ext.setMode(HINT_EFFICIENCY, false)
                        ext.setMode(HINT_PERFORMANCE, true)
                    }
                }
                Log.i(TAG, "Applied power profile: $profile")
            }.onFailure {
                Log.w(TAG, "Failed to set IPowerExt mode for $profile: ${it.message}")
                cachedExt = null
            }
        } else {
            Log.w(TAG, "IPowerExt unavailable while applying $profile")
        }

        // Coordinate thermal ceiling for Performance mode without breaking per-app overrides
        runCatching {
            ThermalUtils.getInstance(context).onPowerProfileChanged(profile == PowerProfile.PERFORMANCE)
        }
    }

    private fun requestTileUpdate(context: Context) {
        runCatching {
            TileService.requestListeningState(
                context.applicationContext,
                ComponentName(context.packageName, PowerProfileTileService::class.java.name),
            )
        }
    }
}
