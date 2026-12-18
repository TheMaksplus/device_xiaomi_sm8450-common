/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.lineageos.settings.rgbled.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.rgbled.RgbLedManager
import org.lineageos.settings.rgbled.RgbLedPrefs
import org.lineageos.settings.rgbled.RgbLedUtils
import org.lineageos.settings.ui.ExpressiveDialog
import org.lineageos.settings.ui.ExpressiveFooter
import org.lineageos.settings.ui.ExpressiveGroup
import org.lineageos.settings.ui.ExpressiveRow
import org.lineageos.settings.ui.ExpressiveScaffold
import org.lineageos.settings.ui.ExpressiveScreen
import org.lineageos.settings.ui.ExpressiveSliderRow
import org.lineageos.settings.ui.ExpressiveSwitchRow
import org.lineageos.settings.ui.ExpressiveTextButton

private data class AppEntry(val packageName: String, val label: String)

private enum class ColorTarget { NOTIF, CALL, CHARGING, TRIGGER }

@Composable
fun RgbLedScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val supported = remember { RgbLedUtils.isSupported() }

    var enabled by remember { mutableStateOf(RgbLedPrefs.isEnabled(context)) }
    var brightness by remember { mutableIntStateOf(RgbLedPrefs.getBrightness(context)) }
    var notifEnabled by remember { mutableStateOf(RgbLedPrefs.isNotifEnabled(context)) }
    var notifMode by remember { mutableIntStateOf(RgbLedPrefs.getNotifMode(context)) }
    var notifColor by remember { mutableIntStateOf(RgbLedPrefs.getNotifColor(context)) }
    var offScreenOn by remember { mutableStateOf(RgbLedPrefs.isOffWhenScreenOn(context)) }
    var respectDnd by remember { mutableStateOf(RgbLedPrefs.isRespectDnd(context)) }
    var callEnabled by remember { mutableStateOf(RgbLedPrefs.isCallEnabled(context)) }
    var callColor by remember { mutableIntStateOf(RgbLedPrefs.getCallColor(context)) }
    var chargingEnabled by remember { mutableStateOf(RgbLedPrefs.isChargingEnabled(context)) }
    var chargingByLevel by remember { mutableStateOf(RgbLedPrefs.isChargingByLevel(context)) }
    var chargingColor by remember { mutableIntStateOf(RgbLedPrefs.getChargingColor(context)) }
    var triggerEnabled by remember { mutableStateOf(RgbLedPrefs.isTriggerFlashEnabled(context)) }
    var triggerColor by remember { mutableIntStateOf(RgbLedPrefs.getTriggerFlashColor(context)) }
    var appColors by remember { mutableStateOf(RgbLedPrefs.getAppColors(context)) }

    var colorDialogTarget by remember { mutableStateOf<ColorTarget?>(null) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showPerAppDialog by remember { mutableStateOf(false) }
    var perAppColorTarget by remember { mutableStateOf<AppEntry?>(null) }

    ExpressiveScaffold(
        title = stringResource(R.string.rgb_led_title),
        onBack = onBack,
    ) { padding ->
        ExpressiveScreen(modifier = Modifier.padding(padding)) {
            ExpressiveGroup(title = "") {
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_title),
                        summaryText = stringResource(
                            if (supported) R.string.rgb_led_master_summary
                            else R.string.charge_boost_unsupported
                        ),
                        isChecked = enabled && supported,
                        isEnabled = supported,
                        onChange = {
                            enabled = it
                            RgbLedPrefs.setEnabled(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ExpressiveSliderRow(
                        title = stringResource(R.string.rgb_led_brightness_title),
                        value = brightness,
                        valueRange = 0..RgbLedUtils.MAX_IMAX_INDEX,
                        valueLabel = { idx ->
                            val ma = RgbLedUtils.IMAX_LABELS_MA[idx.coerceIn(0, RgbLedUtils.MAX_IMAX_INDEX)]
                            "${ma} mA"
                        },
                        enabled = supported && enabled,
                        onValueChange = { brightness = it },
                        onValueChangeFinished = {
                            RgbLedPrefs.setBrightness(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.rgb_led_test_title),
                        summary = stringResource(R.string.rgb_led_test_summary),
                        enabled = supported && enabled,
                        onClick = {
                            RgbLedManager.triggerPreview(context, notifColor, breath = true)
                        },
                    )
                }
            }

            ExpressiveGroup(title = stringResource(R.string.rgb_led_group_notifications)) {
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_notif_title),
                        summaryText = stringResource(R.string.rgb_led_notif_summary),
                        isChecked = notifEnabled,
                        isEnabled = supported && enabled,
                        onChange = {
                            notifEnabled = it
                            RgbLedPrefs.setNotifEnabled(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.rgb_led_notif_mode_title),
                        summary = stringResource(
                            if (notifMode == RgbLedPrefs.MODE_BREATH) R.string.rgb_led_mode_breath
                            else R.string.rgb_led_mode_pulse
                        ),
                        enabled = supported && enabled && notifEnabled,
                        onClick = { showModeDialog = true },
                    )
                }
                item {
                    ColorPickerRow(
                        title = stringResource(R.string.rgb_led_notif_color_title),
                        colorHex = notifColor,
                        enabled = supported && enabled && notifEnabled,
                        onClick = { colorDialogTarget = ColorTarget.NOTIF },
                    )
                }
                item {
                    val count = appColors.size
                    ExpressiveRow(
                        title = stringResource(R.string.rgb_led_per_app_title),
                        summary = if (count == 0) {
                            stringResource(R.string.rgb_led_per_app_summary_empty)
                        } else {
                            stringResource(R.string.rgb_led_per_app_summary_count, count)
                        },
                        enabled = supported && enabled && notifEnabled,
                        onClick = { showPerAppDialog = true },
                    )
                }
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_off_screen_on_title),
                        summaryText = stringResource(R.string.rgb_led_off_screen_on_summary),
                        isChecked = offScreenOn,
                        isEnabled = supported && enabled,
                        onChange = {
                            offScreenOn = it
                            RgbLedPrefs.setOffWhenScreenOn(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_respect_dnd_title),
                        summaryText = stringResource(R.string.rgb_led_respect_dnd_summary),
                        isChecked = respectDnd,
                        isEnabled = supported && enabled && notifEnabled,
                        onChange = {
                            respectDnd = it
                            RgbLedPrefs.setRespectDnd(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
            }

            ExpressiveGroup(title = stringResource(R.string.rgb_led_group_events)) {
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_call_title),
                        summaryText = stringResource(R.string.rgb_led_call_summary),
                        isChecked = callEnabled,
                        isEnabled = supported && enabled,
                        onChange = {
                            callEnabled = it
                            RgbLedPrefs.setCallEnabled(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ColorPickerRow(
                        title = stringResource(R.string.rgb_led_call_color_title),
                        colorHex = callColor,
                        enabled = supported && enabled && callEnabled,
                        onClick = { colorDialogTarget = ColorTarget.CALL },
                    )
                }
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_charging_title),
                        summaryText = stringResource(R.string.rgb_led_charging_summary),
                        isChecked = chargingEnabled,
                        isEnabled = supported && enabled,
                        onChange = {
                            chargingEnabled = it
                            RgbLedPrefs.setChargingEnabled(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_charging_by_level_title),
                        summaryText = stringResource(R.string.rgb_led_charging_by_level_summary),
                        isChecked = chargingByLevel,
                        isEnabled = supported && enabled && chargingEnabled,
                        onChange = {
                            chargingByLevel = it
                            RgbLedPrefs.setChargingByLevel(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                if (!chargingByLevel) {
                    item {
                        ColorPickerRow(
                            title = stringResource(R.string.rgb_led_charging_color_title),
                            colorHex = chargingColor,
                            enabled = supported && enabled && chargingEnabled,
                            onClick = { colorDialogTarget = ColorTarget.CHARGING },
                        )
                    }
                }
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.rgb_led_trigger_flash_title),
                        summaryText = stringResource(R.string.rgb_led_trigger_flash_summary),
                        isChecked = triggerEnabled,
                        isEnabled = supported && enabled,
                        onChange = {
                            triggerEnabled = it
                            RgbLedPrefs.setTriggerFlashEnabled(context, it)
                            RgbLedManager.onSettingsChanged(context)
                        },
                    )
                }
                item {
                    ColorPickerRow(
                        title = stringResource(R.string.rgb_led_trigger_flash_color_title),
                        colorHex = triggerColor,
                        enabled = supported && enabled && triggerEnabled,
                        onClick = { colorDialogTarget = ColorTarget.TRIGGER },
                    )
                }
            }

            ExpressiveFooter(stringResource(R.string.rgb_led_footer))
        }
    }

    if (showModeDialog) {
        ExpressiveDialog(
            onDismissRequest = { showModeDialog = false },
            title = { Text(stringResource(R.string.rgb_led_notif_mode_title)) },
            text = {
                Column {
                    ModeOptionRow(
                        title = stringResource(R.string.rgb_led_mode_breath),
                        selected = notifMode == RgbLedPrefs.MODE_BREATH,
                        onClick = {
                            notifMode = RgbLedPrefs.MODE_BREATH
                            RgbLedPrefs.setNotifMode(context, RgbLedPrefs.MODE_BREATH)
                            RgbLedManager.onSettingsChanged(context)
                            showModeDialog = false
                        },
                    )
                    ModeOptionRow(
                        title = stringResource(R.string.rgb_led_mode_pulse),
                        selected = notifMode == RgbLedPrefs.MODE_PULSE,
                        onClick = {
                            notifMode = RgbLedPrefs.MODE_PULSE
                            RgbLedPrefs.setNotifMode(context, RgbLedPrefs.MODE_PULSE)
                            RgbLedManager.onSettingsChanged(context)
                            showModeDialog = false
                        },
                    )
                }
            },
            confirmButton = {
                ExpressiveTextButton(onClick = { showModeDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val target = colorDialogTarget
    if (target != null) {
        val current = when (target) {
            ColorTarget.NOTIF -> notifColor
            ColorTarget.CALL -> callColor
            ColorTarget.CHARGING -> chargingColor
            ColorTarget.TRIGGER -> triggerColor
        }
        ColorPaletteDialog(
            title = stringResource(R.string.rgb_led_pick_color),
            selectedColor = current,
            allowReset = false,
            onSelect = { picked ->
                when (target) {
                    ColorTarget.NOTIF -> {
                        notifColor = picked
                        RgbLedPrefs.setNotifColor(context, picked)
                    }
                    ColorTarget.CALL -> {
                        callColor = picked
                        RgbLedPrefs.setCallColor(context, picked)
                    }
                    ColorTarget.CHARGING -> {
                        chargingColor = picked
                        RgbLedPrefs.setChargingColor(context, picked)
                    }
                    ColorTarget.TRIGGER -> {
                        triggerColor = picked
                        RgbLedPrefs.setTriggerFlashColor(context, picked)
                    }
                }
                RgbLedManager.onSettingsChanged(context)
                RgbLedManager.triggerPreview(context, picked, breath = target != ColorTarget.TRIGGER)
                colorDialogTarget = null
            },
            onReset = {},
            onDismiss = { colorDialogTarget = null },
        )
    }

    if (showPerAppDialog) {
        PerAppColorsDialog(
            appColors = appColors,
            onPickApp = { entry -> perAppColorTarget = entry },
            onDismiss = { showPerAppDialog = false },
        )
    }

    val appEntry = perAppColorTarget
    if (appEntry != null) {
        ColorPaletteDialog(
            title = appEntry.label,
            selectedColor = appColors[appEntry.packageName] ?: notifColor,
            allowReset = appColors.containsKey(appEntry.packageName),
            onSelect = { picked ->
                RgbLedPrefs.setAppColor(context, appEntry.packageName, picked)
                appColors = RgbLedPrefs.getAppColors(context)
                RgbLedManager.triggerPreview(context, picked, breath = true)
                perAppColorTarget = null
            },
            onReset = {
                RgbLedPrefs.removeAppColor(context, appEntry.packageName)
                appColors = RgbLedPrefs.getAppColors(context)
                perAppColorTarget = null
            },
            onDismiss = { perAppColorTarget = null },
        )
    }
}

@Composable
private fun ColorPickerRow(
    title: String,
    colorHex: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val hexLabel = String.format("#%06X", colorHex and 0xFFFFFF)
    ExpressiveRow(
        title = title,
        summary = hexLabel,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun ModeOptionRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPaletteDialog(
    title: String,
    selectedColor: Int,
    allowReset: Boolean,
    onSelect: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
                for (c in RgbLedPrefs.COLOR_PALETTE) {
                    val isSelected = (c and 0xFFFFFF) == (selectedColor and 0xFFFFFF)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF000000 or c.toLong()))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                            .clickable { onSelect(c) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (c == 0xFFFFFF || c == 0xFFD600 || c == 0x00E5FF || c == 0x00E676) {
                                    Color.Black
                                } else {
                                    Color.White
                                },
                            )
                        }
                    }
                }
            }
        },
        dismissButton = if (allowReset) {
            {
                ExpressiveTextButton(onClick = onReset) {
                    Text(stringResource(R.string.rgb_led_reset_default))
                }
            }
        } else null,
        confirmButton = {
            ExpressiveTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun PerAppColorsDialog(
    appColors: Map<String, Int>,
    onPickApp: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .map { info ->
                    AppEntry(
                        packageName = info.packageName,
                        label = info.loadLabel(pm).toString(),
                    )
                }
                .sortedWith(
                    compareByDescending<AppEntry> { appColors.containsKey(it.packageName) }
                        .thenBy { it.label.lowercase() }
                )
        }
    }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rgb_led_per_app_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.rgb_led_search_apps)) },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        val assigned = appColors[app.packageName]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPickApp(app) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = app.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (assigned != null) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF000000 or assigned.toLong()))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            ExpressiveTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.ok))
            }
        },
    )
}
