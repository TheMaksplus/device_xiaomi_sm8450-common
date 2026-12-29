/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package org.lineageos.settings.gamekey.ui

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.gamekey.GameKeyPrefs
import org.lineageos.settings.ui.ExpressiveDialog
import org.lineageos.settings.ui.ExpressiveFooter
import org.lineageos.settings.ui.ExpressiveGroup
import org.lineageos.settings.ui.ExpressiveRow
import org.lineageos.settings.ui.ExpressiveScaffold
import org.lineageos.settings.ui.ExpressiveScreen
import org.lineageos.settings.ui.ExpressiveSwitchRow
import org.lineageos.settings.ui.ExpressiveTextButton

private enum class ActionSlot {
    LEFT_SINGLE,
    LEFT_LONG,
    RIGHT_SINGLE,
    RIGHT_LONG,
    SLIDER_LEFT,
    SLIDER_RIGHT,
}

private enum class AppPickSlot {
    LEFT_APP,
    RIGHT_APP,
    SLIDER_LEFT_APP,
    SLIDER_RIGHT_APP,
}

private data class InstalledApp(val packageName: String, val label: String)

@Composable
fun GameKeyScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var enabled by remember { mutableStateOf(GameKeyPrefs.isEnabled(context)) }
    var screenOff by remember { mutableStateOf(GameKeyPrefs.isScreenOffEnabled(context)) }
    var leftSingle by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_LEFT_SINGLE, GameKeyPrefs.ACTION_NONE))
    }
    var leftLong by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_LEFT_LONG, GameKeyPrefs.ACTION_TORCH))
    }
    var rightSingle by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_RIGHT_SINGLE, GameKeyPrefs.ACTION_NONE))
    }
    var rightLong by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_RIGHT_LONG, GameKeyPrefs.ACTION_CAMERA))
    }
    var leftApp by remember { mutableStateOf(GameKeyPrefs.getAppPackage(context, GameKeyPrefs.KEY_LEFT_APP)) }
    var rightApp by remember { mutableStateOf(GameKeyPrefs.getAppPackage(context, GameKeyPrefs.KEY_RIGHT_APP)) }
    var sliderLeftAction by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_SLIDER_LEFT_ACTION, GameKeyPrefs.ACTION_NONE))
    }
    var sliderRightAction by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_SLIDER_RIGHT_ACTION, GameKeyPrefs.ACTION_NONE))
    }
    var sliderLeftApp by remember {
        mutableStateOf(GameKeyPrefs.getAppPackage(context, GameKeyPrefs.KEY_SLIDER_LEFT_APP))
    }
    var sliderRightApp by remember {
        mutableStateOf(GameKeyPrefs.getAppPackage(context, GameKeyPrefs.KEY_SLIDER_RIGHT_APP))
    }
    var sliderLeftReverse by remember {
        mutableStateOf(GameKeyPrefs.isSliderReverseEnabled(context, GameKeyPrefs.KEY_SLIDER_LEFT_REVERSE))
    }
    var sliderRightReverse by remember {
        mutableStateOf(GameKeyPrefs.isSliderReverseEnabled(context, GameKeyPrefs.KEY_SLIDER_RIGHT_REVERSE))
    }
    var sliderLeftSleepOnClose by remember {
        mutableStateOf(GameKeyPrefs.isSliderSleepOnClose(context, GameKeyPrefs.KEY_SLIDER_LEFT_SLEEP_ON_CLOSE))
    }
    var sliderRightSleepOnClose by remember {
        mutableStateOf(GameKeyPrefs.isSliderSleepOnClose(context, GameKeyPrefs.KEY_SLIDER_RIGHT_SLEEP_ON_CLOSE))
    }
    var sliderLeftMuteMode by remember {
        mutableStateOf(GameKeyPrefs.getSliderMuteMode(context, GameKeyPrefs.KEY_SLIDER_LEFT_MUTE_MODE))
    }
    var sliderRightMuteMode by remember {
        mutableStateOf(GameKeyPrefs.getSliderMuteMode(context, GameKeyPrefs.KEY_SLIDER_RIGHT_MUTE_MODE))
    }

    var activeActionSlot by remember { mutableStateOf<ActionSlot?>(null) }
    var activeAppSlot by remember { mutableStateOf<AppPickSlot?>(null) }

    ExpressiveScaffold(
        title = stringResource(R.string.gamekey_title),
        onBack = onBack,
    ) { padding ->
        ExpressiveScreen(modifier = Modifier.padding(padding)) {
            ExpressiveGroup(title = "") {
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.gamekey_title),
                        summaryText = stringResource(R.string.gamekey_master_summary),
                        isChecked = enabled,
                        isEnabled = true,
                        onChange = {
                            enabled = it
                            GameKeyPrefs.setEnabled(context, it)
                        },
                    )
                }
                item {
                    ExpressiveSwitchRow(
                        titleText = stringResource(R.string.gamekey_screen_off_title),
                        summaryText = stringResource(R.string.gamekey_screen_off_summary),
                        isChecked = screenOff,
                        isEnabled = enabled,
                        onChange = {
                            screenOff = it
                            GameKeyPrefs.setScreenOffEnabled(context, it)
                        },
                    )
                }
            }

            ExpressiveGroup(title = stringResource(R.string.gamekey_group_left)) {
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_single_press),
                        summary = actionLabel(context, leftSingle),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.LEFT_SINGLE },
                    )
                }
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_long_press),
                        summary = actionLabel(context, leftLong),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.LEFT_LONG },
                    )
                }
                if (leftSingle == GameKeyPrefs.ACTION_LAUNCH_APP || leftLong == GameKeyPrefs.ACTION_LAUNCH_APP) {
                    item {
                        ExpressiveRow(
                            title = stringResource(R.string.gamekey_custom_app_title),
                            summary = resolveAppLabel(context, leftApp),
                            enabled = enabled,
                            onClick = { activeAppSlot = AppPickSlot.LEFT_APP },
                        )
                    }
                }
            }

            ExpressiveGroup(title = stringResource(R.string.gamekey_group_right)) {
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_single_press),
                        summary = actionLabel(context, rightSingle),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.RIGHT_SINGLE },
                    )
                }
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_long_press),
                        summary = actionLabel(context, rightLong),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.RIGHT_LONG },
                    )
                }
                if (rightSingle == GameKeyPrefs.ACTION_LAUNCH_APP || rightLong == GameKeyPrefs.ACTION_LAUNCH_APP) {
                    item {
                        ExpressiveRow(
                            title = stringResource(R.string.gamekey_custom_app_title),
                            summary = resolveAppLabel(context, rightApp),
                            enabled = enabled,
                            onClick = { activeAppSlot = AppPickSlot.RIGHT_APP },
                        )
                    }
                }
            }

            ExpressiveGroup(title = stringResource(R.string.gamekey_group_sliders)) {
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_slider_left_title),
                        summary = actionLabel(context, sliderLeftAction),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.SLIDER_LEFT },
                    )
                }
                if (sliderLeftAction == GameKeyPrefs.ACTION_LAUNCH_APP) {
                    item {
                        ExpressiveRow(
                            title = stringResource(R.string.gamekey_slider_left_app_title),
                            summary = resolveAppLabel(context, sliderLeftApp),
                            enabled = enabled,
                            onClick = { activeAppSlot = AppPickSlot.SLIDER_LEFT_APP },
                        )
                    }
                }
                if (GameKeyPrefs.supportsReverseClose(sliderLeftAction)) {
                    item {
                        ExpressiveSwitchRow(
                            titleText = stringResource(R.string.gamekey_slider_reverse_title),
                            summaryText = reverseSummary(
                                context, sliderLeftAction, sliderLeftSleepOnClose, sliderLeftMuteMode
                            ),
                            isChecked = sliderLeftReverse,
                            isEnabled = enabled,
                            onChange = {
                                sliderLeftReverse = it
                                GameKeyPrefs.setSliderReverseEnabled(
                                    context, GameKeyPrefs.KEY_SLIDER_LEFT_REVERSE, it
                                )
                            },
                        )
                    }
                    if (sliderLeftReverse && GameKeyPrefs.isAppLaunchAction(sliderLeftAction)) {
                        item {
                            ExpressiveSwitchRow(
                                titleText = stringResource(R.string.gamekey_slider_sleep_on_close_title),
                                summaryText = stringResource(
                                    if (sliderLeftSleepOnClose) R.string.gamekey_slider_sleep_on_close_on
                                    else R.string.gamekey_slider_sleep_on_close_off
                                ),
                                isChecked = sliderLeftSleepOnClose,
                                isEnabled = enabled,
                                onChange = {
                                    sliderLeftSleepOnClose = it
                                    GameKeyPrefs.setSliderSleepOnClose(
                                        context, GameKeyPrefs.KEY_SLIDER_LEFT_SLEEP_ON_CLOSE, it
                                    )
                                },
                            )
                        }
                    }
                    if (sliderLeftReverse && sliderLeftAction == GameKeyPrefs.ACTION_MUTE_TOGGLE) {
                        item {
                            ExpressiveRow(
                                title = stringResource(R.string.gamekey_slider_mute_mode_title),
                                summary = stringResource(
                                    if (sliderLeftMuteMode == GameKeyPrefs.MUTE_MODE_VIBRATE)
                                        R.string.gamekey_slider_mute_mode_vibrate
                                    else R.string.gamekey_slider_mute_mode_silent
                                ),
                                enabled = enabled,
                                onClick = {
                                    val next = if (sliderLeftMuteMode == GameKeyPrefs.MUTE_MODE_VIBRATE)
                                        GameKeyPrefs.MUTE_MODE_SILENT else GameKeyPrefs.MUTE_MODE_VIBRATE
                                    sliderLeftMuteMode = next
                                    GameKeyPrefs.setSliderMuteMode(
                                        context, GameKeyPrefs.KEY_SLIDER_LEFT_MUTE_MODE, next
                                    )
                                },
                            )
                        }
                    }
                }
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_slider_right_title),
                        summary = actionLabel(context, sliderRightAction),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.SLIDER_RIGHT },
                    )
                }
                if (sliderRightAction == GameKeyPrefs.ACTION_LAUNCH_APP) {
                    item {
                        ExpressiveRow(
                            title = stringResource(R.string.gamekey_slider_right_app_title),
                            summary = resolveAppLabel(context, sliderRightApp),
                            enabled = enabled,
                            onClick = { activeAppSlot = AppPickSlot.SLIDER_RIGHT_APP },
                        )
                    }
                }
                if (GameKeyPrefs.supportsReverseClose(sliderRightAction)) {
                    item {
                        ExpressiveSwitchRow(
                            titleText = stringResource(R.string.gamekey_slider_reverse_title),
                            summaryText = reverseSummary(
                                context, sliderRightAction, sliderRightSleepOnClose, sliderRightMuteMode
                            ),
                            isChecked = sliderRightReverse,
                            isEnabled = enabled,
                            onChange = {
                                sliderRightReverse = it
                                GameKeyPrefs.setSliderReverseEnabled(
                                    context, GameKeyPrefs.KEY_SLIDER_RIGHT_REVERSE, it
                                )
                            },
                        )
                    }
                    if (sliderRightReverse && GameKeyPrefs.isAppLaunchAction(sliderRightAction)) {
                        item {
                            ExpressiveSwitchRow(
                                titleText = stringResource(R.string.gamekey_slider_sleep_on_close_title),
                                summaryText = stringResource(
                                    if (sliderRightSleepOnClose) R.string.gamekey_slider_sleep_on_close_on
                                    else R.string.gamekey_slider_sleep_on_close_off
                                ),
                                isChecked = sliderRightSleepOnClose,
                                isEnabled = enabled,
                                onChange = {
                                    sliderRightSleepOnClose = it
                                    GameKeyPrefs.setSliderSleepOnClose(
                                        context, GameKeyPrefs.KEY_SLIDER_RIGHT_SLEEP_ON_CLOSE, it
                                    )
                                },
                            )
                        }
                    }
                    if (sliderRightReverse && sliderRightAction == GameKeyPrefs.ACTION_MUTE_TOGGLE) {
                        item {
                            ExpressiveRow(
                                title = stringResource(R.string.gamekey_slider_mute_mode_title),
                                summary = stringResource(
                                    if (sliderRightMuteMode == GameKeyPrefs.MUTE_MODE_VIBRATE)
                                        R.string.gamekey_slider_mute_mode_vibrate
                                    else R.string.gamekey_slider_mute_mode_silent
                                ),
                                enabled = enabled,
                                onClick = {
                                    val next = if (sliderRightMuteMode == GameKeyPrefs.MUTE_MODE_VIBRATE)
                                        GameKeyPrefs.MUTE_MODE_SILENT else GameKeyPrefs.MUTE_MODE_VIBRATE
                                    sliderRightMuteMode = next
                                    GameKeyPrefs.setSliderMuteMode(
                                        context, GameKeyPrefs.KEY_SLIDER_RIGHT_MUTE_MODE, next
                                    )
                                },
                            )
                        }
                    }
                }
            }

            ExpressiveFooter(stringResource(R.string.gamekey_footer))
        }
    }

    val slot = activeActionSlot
    if (slot != null) {
        val options = if (slot == ActionSlot.SLIDER_LEFT || slot == ActionSlot.SLIDER_RIGHT) {
            GameKeyPrefs.SLIDER_ACTIONS
        } else {
            GameKeyPrefs.ALL_TRIGGER_ACTIONS
        }
        val current = when (slot) {
            ActionSlot.LEFT_SINGLE -> leftSingle
            ActionSlot.LEFT_LONG -> leftLong
            ActionSlot.RIGHT_SINGLE -> rightSingle
            ActionSlot.RIGHT_LONG -> rightLong
            ActionSlot.SLIDER_LEFT -> sliderLeftAction
            ActionSlot.SLIDER_RIGHT -> sliderRightAction
        }
        ActionPickerDialog(
            title = stringResource(R.string.gamekey_pick_action),
            options = options,
            selected = current,
            onSelect = { chosen ->
                when (slot) {
                    ActionSlot.LEFT_SINGLE -> {
                        leftSingle = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_LEFT_SINGLE, chosen)
                    }
                    ActionSlot.LEFT_LONG -> {
                        leftLong = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_LEFT_LONG, chosen)
                    }
                    ActionSlot.RIGHT_SINGLE -> {
                        rightSingle = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_RIGHT_SINGLE, chosen)
                    }
                    ActionSlot.RIGHT_LONG -> {
                        rightLong = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_RIGHT_LONG, chosen)
                    }
                    ActionSlot.SLIDER_LEFT -> {
                        sliderLeftAction = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_SLIDER_LEFT_ACTION, chosen)
                    }
                    ActionSlot.SLIDER_RIGHT -> {
                        sliderRightAction = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_SLIDER_RIGHT_ACTION, chosen)
                    }
                }
                activeActionSlot = null
            },
            onDismiss = { activeActionSlot = null },
        )
    }

    val appSlot = activeAppSlot
    if (appSlot != null) {
        SingleAppPickerDialog(
            title = stringResource(R.string.gamekey_custom_app_title),
            onSelect = { pkg ->
                when (appSlot) {
                    AppPickSlot.LEFT_APP -> {
                        leftApp = pkg
                        GameKeyPrefs.setAppPackage(context, GameKeyPrefs.KEY_LEFT_APP, pkg)
                    }
                    AppPickSlot.RIGHT_APP -> {
                        rightApp = pkg
                        GameKeyPrefs.setAppPackage(context, GameKeyPrefs.KEY_RIGHT_APP, pkg)
                    }
                    AppPickSlot.SLIDER_LEFT_APP -> {
                        sliderLeftApp = pkg
                        GameKeyPrefs.setAppPackage(context, GameKeyPrefs.KEY_SLIDER_LEFT_APP, pkg)
                    }
                    AppPickSlot.SLIDER_RIGHT_APP -> {
                        sliderRightApp = pkg
                        GameKeyPrefs.setAppPackage(context, GameKeyPrefs.KEY_SLIDER_RIGHT_APP, pkg)
                    }
                }
                activeAppSlot = null
            },
            onDismiss = { activeAppSlot = null },
        )
    }
}

private fun actionLabel(context: Context, action: String): String {
    val resId = when (action) {
        GameKeyPrefs.ACTION_TORCH -> R.string.gamekey_action_torch
        GameKeyPrefs.ACTION_WALLET -> R.string.gamekey_action_wallet
        GameKeyPrefs.ACTION_CAMERA -> R.string.gamekey_action_camera
        GameKeyPrefs.ACTION_SCREENSHOT -> R.string.gamekey_action_screenshot
        GameKeyPrefs.ACTION_MEDIA_PLAY_PAUSE -> R.string.gamekey_action_media_play_pause
        GameKeyPrefs.ACTION_MEDIA_NEXT -> R.string.gamekey_action_media_next
        GameKeyPrefs.ACTION_MEDIA_PREV -> R.string.gamekey_action_media_prev
        GameKeyPrefs.ACTION_VOLUME_UP -> R.string.gamekey_action_volume_up
        GameKeyPrefs.ACTION_VOLUME_DOWN -> R.string.gamekey_action_volume_down
        GameKeyPrefs.ACTION_MUTE_TOGGLE -> R.string.gamekey_action_mute_toggle
        GameKeyPrefs.ACTION_DND_TOGGLE -> R.string.gamekey_action_dnd_toggle
        GameKeyPrefs.ACTION_ROTATION_TOGGLE -> R.string.gamekey_action_rotation_toggle
        GameKeyPrefs.ACTION_LOCK_SCREEN -> R.string.gamekey_action_lock_screen
        GameKeyPrefs.ACTION_BYPASS_CHARGE -> R.string.charging_bypass_title
        GameKeyPrefs.ACTION_LAUNCH_GAMESPACE -> R.string.gamekey_action_gamespace
        GameKeyPrefs.ACTION_LAUNCH_APP -> R.string.gamekey_action_launch_app
        else -> R.string.gamekey_action_none
    }
    return context.getString(resId)
}

private fun resolveAppLabel(context: Context, pkg: String): String {
    if (pkg.isEmpty()) return context.getString(R.string.gamekey_custom_app_unset)
    return try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        pkg
    }
}

@Composable
private fun ActionPickerDialog(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                items(options) { opt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(opt) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = opt == selected, onClick = { onSelect(opt) })
                        Spacer(Modifier.width(8.dp))
                        Text(text = actionLabel(context, opt), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            ExpressiveTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun SingleAppPickerDialog(
    title: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }

    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps
        else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(app.packageName) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(text = app.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            ExpressiveTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

private fun loadLaunchableApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    return pm.getInstalledApplications(PackageManager.GET_META_DATA)
        .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
        .map { InstalledApp(it.packageName, it.loadLabel(pm).toString()) }
        .sortedBy { it.label.lowercase() }
}

private fun reverseSummary(
    context: Context,
    action: String,
    sleepOnClose: Boolean,
    muteMode: String,
): String = when (action) {
    GameKeyPrefs.ACTION_TORCH -> context.getString(R.string.gamekey_slider_reverse_torch)
    GameKeyPrefs.ACTION_DND_TOGGLE -> context.getString(R.string.gamekey_slider_reverse_dnd)
    GameKeyPrefs.ACTION_ROTATION_TOGGLE -> context.getString(R.string.gamekey_slider_reverse_rotation)
    GameKeyPrefs.ACTION_BYPASS_CHARGE -> context.getString(R.string.gamekey_slider_reverse_bypass)
    GameKeyPrefs.ACTION_MEDIA_PLAY_PAUSE -> context.getString(R.string.gamekey_slider_reverse_media)
    GameKeyPrefs.ACTION_MUTE_TOGGLE -> context.getString(
        if (muteMode == GameKeyPrefs.MUTE_MODE_VIBRATE)
            R.string.gamekey_slider_reverse_mute_vibrate
        else R.string.gamekey_slider_reverse_mute_silent
    )
    GameKeyPrefs.ACTION_CAMERA,
    GameKeyPrefs.ACTION_WALLET,
    GameKeyPrefs.ACTION_LAUNCH_GAMESPACE,
    GameKeyPrefs.ACTION_LAUNCH_APP -> context.getString(
        if (sleepOnClose) R.string.gamekey_slider_reverse_app_sleep
        else R.string.gamekey_slider_reverse_app
    )
    else -> ""
}
