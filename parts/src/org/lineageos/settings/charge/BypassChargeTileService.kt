/*
 * SPDX-FileCopyrightText: The Evolution X Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import org.lineageos.settings.R

class BypassChargeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (!ChargeBoostUtils.isBypassSupported()) {
            updateTileState()
            return
        }
        val target = !ChargeBoostUtils.isBypassEnabled()
        ChargeBoostUtils.setBypassEnabled(target, this)
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.bypass_charge_title)
        if (!ChargeBoostUtils.isBypassSupported()) {
            tile.state = Tile.STATE_UNAVAILABLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                tile.subtitle = getString(R.string.charge_boost_unsupported)
            }
            tile.updateTile()
            return
        }
        val active = ChargeBoostUtils.isBypassEnabled()
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            tile.subtitle = getString(if (active) R.string.bypass_charge_on else R.string.bypass_charge_off)
        }
        tile.updateTile()
    }
}
