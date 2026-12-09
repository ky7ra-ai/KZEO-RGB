package com.kzeo.rgb

import android.app.Notification
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Watches incoming notifications and lights the ring for apps that have a rule. */
class LightNotifService : NotificationListenerService() {

    private val last = HashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        try {
            if (!Prefs.notifEnabled(this)) return
            val pkg = s.packageName
            if (pkg == packageName) return
            val n = s.notification
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            val transport = n.category == Notification.CATEGORY_TRANSPORT
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0 && !transport) return
            val rule = NotifRules.find(this, pkg) ?: return
            if (!rule.enabled) return
            val now = SystemClock.elapsedRealtime()
            val gap = if (transport) 8000L else 2500L
            if (now - (last[pkg] ?: 0L) < gap) return
            last[pkg] = now
            NotifPlayer.play(this, rule, Prefs.notifSeconds(this))
        } catch (e: Throwable) {
        }
    }
}
