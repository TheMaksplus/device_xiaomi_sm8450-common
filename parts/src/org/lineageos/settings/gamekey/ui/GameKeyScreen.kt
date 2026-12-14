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
import androidx.compose.material3.Checkbox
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

private enum class ActionSlot { LEFT_SINGLE, LEFT_LONG, RIGHT_SINGLE, RIGHT_LONG, SLIDER }
private enum class AppPickSlot { LEFT_APP, RIGHT_APP }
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
    var sliderAction by remember {
        mutableStateOf(GameKeyPrefs.getAction(context, GameKeyPrefs.KEY_SLIDER_ACTION, GameKeyPrefs.ACTION_NONE))
    }
    var leftApp by remember { mutableStateOf(GameKeyPrefs.getAppPackage(context, GameKeyPrefs.KEY_LEFT_APP)) }
    var rightApp by remember { mutableStateOf(GameKeyPrefs.getAppPackage(context, GameKeyPrefs.KEY_RIGHT_APP)) }
    var customGames by remember { mutableStateOf(GameKeyPrefs.getCustomGames(context)) }

    var activeActionSlot by remember { mutableStateOf<ActionSlot?>(null) }
    var activeAppSlot by remember { mutableStateOf<AppPickSlot?>(null) }
    var showCustomGamesDialog by remember { mutableStateOf(false) }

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

            ExpressiveGroup(title = stringResource(R.string.gamekey_group_games)) {
                item {
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_slider_action_title),
                        summary = actionLabel(context, sliderAction),
                        enabled = enabled,
                        onClick = { activeActionSlot = ActionSlot.SLIDER },
                    )
                }
                item {
                    val count = customGames.size
                    ExpressiveRow(
                        title = stringResource(R.string.gamekey_custom_games_title),
                        summary = if (count == 0) {
                            stringResource(R.string.gamekey_custom_games_summary_empty)
                        } else {
                            stringResource(R.string.gamekey_custom_games_summary_count, count)
                        },
                        enabled = enabled,
                        onClick = { showCustomGamesDialog = true },
                    )
                }
            }

            ExpressiveFooter(stringResource(R.string.gamekey_footer))
        }
    }

    val slot = activeActionSlot
    if (slot != null) {
        val options = if (slot == ActionSlot.SLIDER) GameKeyPrefs.SLIDER_ACTIONS
        else GameKeyPrefs.ALL_TRIGGER_ACTIONS
        val current = when (slot) {
            ActionSlot.LEFT_SINGLE -> leftSingle
            ActionSlot.LEFT_LONG -> leftLong
            ActionSlot.RIGHT_SINGLE -> rightSingle
            ActionSlot.RIGHT_LONG -> rightLong
            ActionSlot.SLIDER -> sliderAction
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
                    ActionSlot.SLIDER -> {
                        sliderAction = chosen
                        GameKeyPrefs.setAction(context, GameKeyPrefs.KEY_SLIDER_ACTION, chosen)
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
                }
                activeAppSlot = null
            },
            onDismiss = { activeAppSlot = null },
        )
    }

    if (showCustomGamesDialog) {
        MultiAppPickerDialog(
            title = stringResource(R.string.gamekey_custom_games_title),
            selected = customGames,
            onSave = { updated ->
                customGames = updated
                GameKeyPrefs.setCustomGames(context, updated)
                showCustomGamesDialog = false
            },
            onDismiss = { showCustomGamesDialog = false },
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
        GameKeyPrefs.ACTION_MUTE_TOGGLE -> R.string.gamekey_action_mute_toggle
        GameKeyPrefs.ACTION_DND_TOGGLE -> R.string.gamekey_action_dnd_toggle
        GameKeyPrefs.ACTION_BYPASS_CHARGE -> R.string.bypass_charge_title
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

@Composable
private fun MultiAppPickerDialog(
    title: String,
    selected: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var current by remember { mutableStateOf(selected) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            loadLaunchableApps(context).sortedWith(
                compareByDescending<InstalledApp> { selected.contains(it.packageName) }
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
                        val checked = current.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    current = if (checked) current - app.packageName else current + app.packageName
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    current = if (it) current + app.packageName else current - app.packageName
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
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
            }
        },
        dismissButton = {
            ExpressiveTextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
        confirmButton = {
            ExpressiveTextButton(onClick = { onSave(current) }) {
                Text(stringResource(android.R.string.ok))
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
