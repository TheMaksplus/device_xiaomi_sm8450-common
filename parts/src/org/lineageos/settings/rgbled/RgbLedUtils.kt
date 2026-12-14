/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.rgbled

import android.util.Log
import java.io.File
import java.util.concurrent.Executors

object RgbLedUtils {
    private const val TAG = "RgbLedUtils"
    private const val LED_DIR = "/sys/class/leds/aw22xxx_led"
    private const val NODE_HWEN = "$LED_DIR/hwen"
    private const val NODE_IMAX = "$LED_DIR/imax"
    private const val NODE_RGB = "$LED_DIR/rgb"
    private const val NODE_FRQ = "$LED_DIR/frq"
    private const val NODE_EFFECT = "$LED_DIR/effect"
    private const val NODE_CFG = "$LED_DIR/cfg"

    const val EFFECT_OFF = 0
    const val EFFECT_SOLID = 1
    const val EFFECT_BREATH = 2
    const val EFFECT_COLLISION = 3
    const val EFFECT_SKYLINE = 4
    const val EFFECT_FLOWER = 5
    const val EFFECT_GAME = 18

    const val MAX_IMAX_INDEX = 7 // 20mA hardware driver cap

    val IMAX_LABELS_MA = intArrayOf(2, 3, 4, 6, 9, 10, 15, 20)

    private val executor = Executors.newSingleThreadExecutor()

    fun isSupported(): Boolean = File(NODE_EFFECT).exists() && File(NODE_CFG).exists()

    private fun writeNode(path: String, value: String): Boolean {
        return try {
            File(path).writeText(value)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to write '$value' to $path: ${e.message}")
            false
        }
    }

    private fun applyRgbToAllZones(rgbHex: Int) {
        val color = rgbHex and 0xFFFFFF
        val hexStr = String.format("%06x", color)
        for (zone in 0..8) {
            writeNode(NODE_RGB, "$zone $hexStr")
        }
    }

    fun setSolid(rgbHex: Int, imaxIndex: Int) {
        if (!isSupported()) return
        val clampedImax = imaxIndex.coerceIn(0, MAX_IMAX_INDEX)
        executor.execute {
            writeNode(NODE_HWEN, "1")
            writeNode(NODE_IMAX, clampedImax.toString())
            applyRgbToAllZones(rgbHex)
            writeNode(NODE_EFFECT, EFFECT_SOLID.toString())
            writeNode(NODE_CFG, "2")
        }
    }

    fun setBreath(rgbHex: Int, imaxIndex: Int, periodMs: Int = 1024) {
        if (!isSupported()) return
        val clampedImax = imaxIndex.coerceIn(0, MAX_IMAX_INDEX)
        val clampedFrq = periodMs.coerceIn(128, 3072)
        executor.execute {
            writeNode(NODE_HWEN, "1")
            writeNode(NODE_IMAX, clampedImax.toString())
            applyRgbToAllZones(rgbHex)
            writeNode(NODE_FRQ, clampedFrq.toString())
            writeNode(NODE_EFFECT, EFFECT_BREATH.toString())
            writeNode(NODE_CFG, "2")
        }
    }

    fun setPreset(effectId: Int, imaxIndex: Int) {
        if (!isSupported()) return
        val clampedImax = imaxIndex.coerceIn(0, MAX_IMAX_INDEX)
        executor.execute {
            writeNode(NODE_HWEN, "1")
            writeNode(NODE_IMAX, clampedImax.toString())
            writeNode(NODE_EFFECT, effectId.toString())
            writeNode(NODE_CFG, "1")
        }
    }

    fun turnOff() {
        if (!isSupported()) return
        executor.execute {
            writeNode(NODE_EFFECT, EFFECT_OFF.toString())
            writeNode(NODE_CFG, "1")
        }
    }
}
