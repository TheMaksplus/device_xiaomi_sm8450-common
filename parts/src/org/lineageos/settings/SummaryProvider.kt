/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings

import android.content.ContentProvider
import android.content.Context
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import org.lineageos.settings.auxcamera.AuxCameraUtils
import org.lineageos.settings.charge.ChargeBoostUtils
import org.lineageos.settings.gamekey.GameKeyPrefs
import org.lineageos.settings.rgbled.RgbLedPrefs
import org.lineageos.settings.rgbled.RgbLedUtils
import org.lineageos.settings.saturation.SaturationUtils
import org.lineageos.settings.thermal.ThermalUtils

/**
 * Live subtitles for the Parts entries in Settings. Settings calls the method named by the first
 * path segment of the `com.android.settings.summary_uri` meta-data and shows the returned
 * `com.android.settings.summary` instead of the static summary.
 */
class SummaryProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        val summary = when (method) {
            METHOD_THERMAL -> context.getString(
                if (ThermalUtils.getInstance(context).enabled) R.string.tile_on else R.string.tile_off
            )
            METHOD_AUX_CAMERA -> context.getString(
                if (AuxCameraUtils.isEnabled(context)) R.string.tile_on else R.string.tile_off
            )
            METHOD_CHARGE_BOOST -> context.getString(
                if (ChargeBoostUtils.isSupported() && ChargeBoostUtils.isEnabled(context)) {
                    R.string.tile_on
                } else {
                    R.string.tile_off
                }
            )
            METHOD_SATURATION -> "${SaturationUtils.get(context)}%"
            METHOD_RGB_LED -> getRgbLedSummary(context)
            METHOD_GAME_KEY -> getGameKeySummary(context)
            else -> return null
        }
        return Bundle().apply { putString(KEY_SUMMARY, summary) }
    }


    private fun getRgbLedSummary(context: Context): String {
        if (!RgbLedUtils.isSupported()) {
            return context.getString(R.string.charge_boost_unsupported)
        }
        return context.getString(
            if (RgbLedPrefs.isEnabled(context)) R.string.bypass_charge_on
            else R.string.bypass_charge_off
        )
    }

    private fun getGameKeySummary(context: Context): String {
        return context.getString(
            if (GameKeyPrefs.isEnabled(context)) R.string.bypass_charge_on
            else R.string.bypass_charge_off
        )
    }

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?,
        selectionArgs: Array<String>?, sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?
    ): Int = 0

    companion object {
        private const val KEY_SUMMARY = "com.android.settings.summary"
        private const val METHOD_THERMAL = "thermalSummary"
        private const val METHOD_AUX_CAMERA = "auxCameraSummary"
        private const val METHOD_SATURATION = "saturationSummary"
        private const val METHOD_CHARGE_BOOST = "chargeBoostSummary"
        private const val METHOD_RGB_LED = "rgbLedSummary"
        private const val METHOD_GAME_KEY = "gameKeySummary"
    }
}
