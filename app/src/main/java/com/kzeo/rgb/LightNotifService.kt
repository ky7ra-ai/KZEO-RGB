package com.kzeo.rgb

import android.app.Notification
import android.content.ComponentName
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Watches incoming notifications and lights the ring for apps that have a rule. */
class LightNotifService : NotificationListenerService() {

    private val last = HashMap<String, Long>()

    private var watched: List<MediaController> = emptyList()
    private val comp by lazy { ComponentName(this, LightNotifService::class.java) }

    private val mediaCb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            evalMusic()
        }

        override fun onSessionDestroyed() {
            evalMusic()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        watch(list ?: emptyList())
        evalMusic()
    }

    private fun watch(list: List<MediaController>) {
        for (c in watched) try { c.unregisterCallback(mediaCb) } catch (e: Throwable) {}
        watched = list
        for (c in watched) try { c.registerCallback(mediaCb) } catch (e: Throwable) {}
    }

    /** Starts or stops the music rhythm depending on whether a chosen app is playing. */
    fun evalMusic() {
        try {
            if (!Prefs.musicOn(this) || !Prefs.ringOn(this)) {
                MusicPlayer.stop()
                return
            }
            val chosen = Prefs.musicApps(this)
            val now = watched.any {
                chosen.contains(it.packageName) && it.playbackState?.state == PlaybackState.STATE_PLAYING
            }
            if (now) MusicPlayer.start(this) else MusicPlayer.stop()
        } catch (e: Throwable) {
            Prefs.addNotifLog(this, "music error: " + e.javaClass.simpleName)
        }
    }

    override fun onListenerConnected() {
        Prefs.addNotifLog(this, "listener connected")
        instance = this
        try {
            val m = getSystemService(MediaSessionManager::class.java)
            m.addOnActiveSessionsChangedListener(sessionsListener, comp)
            watch(m.getActiveSessions(comp))
            evalMusic()
        } catch (e: Throwable) {
            Prefs.addNotifLog(this, "media sessions: " + e.javaClass.simpleName)
        }
    }

    override fun onDestroy() {
        try {
            getSystemService(MediaSessionManager::class.java).removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (e: Throwable) {
        }
        watch(emptyList())
        MusicPlayer.stop()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: LightNotifService? = null

        fun reeval() {
            instance?.evalMusic()
        }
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
            if (!Prefs.ringOn(this)) {
                Prefs.addNotifLog(this, "$pkg: skipped (RGB ring is off)")
                return
            }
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
