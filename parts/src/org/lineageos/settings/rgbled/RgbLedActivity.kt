/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.rgbled

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.lineageos.settings.rgbled.ui.RgbLedScreen
import org.lineageos.settings.ui.ExpressiveTheme

class RgbLedActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        RgbLedManager.startService(this)
        setContent {
            ExpressiveTheme {
                RgbLedScreen(onBack = { finish() })
            }
        }
    }
}
