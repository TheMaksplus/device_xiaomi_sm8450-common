/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.powerprofile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.lineageos.settings.R
import org.lineageos.settings.ui.ExpressiveFooter
import org.lineageos.settings.ui.ExpressiveGroup
import org.lineageos.settings.ui.ExpressiveRow
import org.lineageos.settings.ui.ExpressiveScaffold
import org.lineageos.settings.ui.ExpressiveScreen
import org.lineageos.settings.ui.ExpressiveStatusChip
import org.lineageos.settings.ui.ExpressiveTheme
import org.lineageos.settings.ui.ExpressiveTone

class PowerProfileActivity : ComponentActivity() {
    private var selected by mutableStateOf(PowerProfile.BALANCED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        selected = PowerProfileUtils.getProfile(this)

        setContent {
            ExpressiveTheme {
                ExpressiveScaffold(
                    title = stringResource(R.string.power_profile_title),
                    onBack = { finish() },
                ) { padding ->
                    PowerProfileContent(
                        selected = selected,
                        onSelect = { profile ->
                            selected = profile
                            PowerProfileUtils.setProfile(this, profile)
                        },
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        selected = PowerProfileUtils.getProfile(this)
    }
}

@Composable
private fun PowerProfileContent(
    selected: PowerProfile,
    onSelect: (PowerProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTone = when (selected) {
        PowerProfile.EFFICIENCY -> ExpressiveTone.Positive
        PowerProfile.BALANCED -> ExpressiveTone.Neutral
        PowerProfile.PERFORMANCE -> ExpressiveTone.Warning
    }

    ExpressiveScreen(modifier = modifier) {
        ExpressiveGroup(title = stringResource(R.string.power_profile_current_section)) {
            item {
                ExpressiveRow(
                    title = stringResource(selected.titleRes),
                    summary = stringResource(selected.detailRes),
                    trailing = {
                        ExpressiveStatusChip(
                            text = stringResource(R.string.power_profile_active_chip),
                            tone = activeTone,
                        )
                    },
                )
            }
        }

        ExpressiveGroup(title = stringResource(R.string.power_profile_modes_section)) {
            item {
                ExpressiveRow(
                    title = stringResource(PowerProfile.EFFICIENCY.titleRes),
                    summary = stringResource(PowerProfile.EFFICIENCY.summaryRes),
                    icon = Icons.Rounded.Eco,
                    onClick = { onSelect(PowerProfile.EFFICIENCY) },
                    trailing = {
                        RadioButton(
                            selected = selected == PowerProfile.EFFICIENCY,
                            onClick = { onSelect(PowerProfile.EFFICIENCY) },
                        )
                    },
                )
            }
            item {
                ExpressiveRow(
                    title = stringResource(PowerProfile.BALANCED.titleRes),
                    summary = stringResource(PowerProfile.BALANCED.summaryRes),
                    icon = Icons.Rounded.Balance,
                    onClick = { onSelect(PowerProfile.BALANCED) },
                    trailing = {
                        RadioButton(
                            selected = selected == PowerProfile.BALANCED,
                            onClick = { onSelect(PowerProfile.BALANCED) },
                        )
                    },
                )
            }
            item {
                ExpressiveRow(
                    title = stringResource(PowerProfile.PERFORMANCE.titleRes),
                    summary = stringResource(PowerProfile.PERFORMANCE.summaryRes),
                    icon = Icons.Rounded.Bolt,
                    onClick = { onSelect(PowerProfile.PERFORMANCE) },
                    trailing = {
                        RadioButton(
                            selected = selected == PowerProfile.PERFORMANCE,
                            onClick = { onSelect(PowerProfile.PERFORMANCE) },
                        )
                    },
                )
            }
        }

        ExpressiveFooter(text = stringResource(R.string.power_profile_footer))
    }
}
