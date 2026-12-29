/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.powerprofile

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class PowerProfileTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile(PowerProfileUtils.getProfile(this))
    }

    override fun onClick() {
        super.onClick()
        val next = PowerProfileUtils.cycleProfile(this)
        updateTile(next)
    }

    private fun updateTile(profile: PowerProfile) {
        val tile = qsTile ?: return
        tile.state = when (profile) {
            PowerProfile.BALANCED -> Tile.STATE_INACTIVE
            PowerProfile.EFFICIENCY, PowerProfile.PERFORMANCE -> Tile.STATE_ACTIVE
        }
        tile.subtitle = getString(profile.titleRes)
        tile.updateTile()
    }
}
