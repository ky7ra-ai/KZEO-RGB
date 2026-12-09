package com.kzeo.rgb

import android.app.Notification
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Watches incoming notifications and lights the ring for apps that have a rule. */
class LightNotifService : NotificationListenerService() {

    private val last = HashMap<String, Long>()

    override fun onListenerConnected() {
        Prefs.addNotifLog(this, "listener connected")
    }

    override fun onListenerDisconnected() {
        Prefs.addNotifLog(this, "listener disconnected")
        try {
            requestRebind(android.content.ComponentName(this, LightNotifService::class.java))
        } catch (e: Throwable) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        try {
            val pkg = s.packageName
            if (pkg == packageName) return
            val rule = NotifRules.find(this, pkg) ?: return
            if (!Prefs.notifEnabled(this)) {
                Prefs.addNotifLog(this, "$pkg: skipped (master switch off)")
                return
            }
            if (!rule.enabled) {
                Prefs.addNotifLog(this, "$pkg: skipped (rule off)")
                return
            }
            val n = s.notification
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            val transport = n.category == Notification.CATEGORY_TRANSPORT
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0 && !transport) {
                Prefs.addNotifLog(this, "$pkg: skipped (ongoing)")
                return
            }
            val now = SystemClock.elapsedRealtime()
            val gap = if (transport) 8000L else 2500L
            if (now - (last[pkg] ?: 0L) < gap) return
            last[pkg] = now
            Prefs.addNotifLog(this, "$pkg: playing")
            NotifPlayer.play(this, rule, Prefs.notifSeconds(this))
        } catch (e: Throwable) {
            Prefs.addNotifLog(this, "error: " + e.javaClass.simpleName)
        }
    }
}
