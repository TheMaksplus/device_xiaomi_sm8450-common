/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.rgbled

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class RgbLedNotificationService : NotificationListenerService() {

    private val callKeys = HashSet<String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        RgbLedManager.initState(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val category = notification.category
        if (category == Notification.CATEGORY_CALL) {
            callKeys.add(sbn.key)
            RgbLedManager.onCallActive(true)
            return
        }

        if (sbn.isOngoing) return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_LOCAL_ONLY) != 0 && !sbn.isClearable) return

        val ranking = Ranking()
        val hasRanking = currentRanking?.getRanking(sbn.key, ranking) == true
        if (hasRanking && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return

        val color = RgbLedPrefs.getColorForApp(this, pkg)
        RgbLedManager.onNotificationArrived(sbn.key, color)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        if (callKeys.remove(key)) {
            if (callKeys.isEmpty()) {
                RgbLedManager.onCallActive(false)
            }
            return
        }
        RgbLedManager.onNotificationDismissed(key)
    }
}
