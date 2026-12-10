package com.kzeo.rgb

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject

/** One app's notification light: kind 0 = one color, 1 = two colors, 2 = breathe, 3 = rainbow. */
class NotifRule(
    val pkg: String,
    var kind: Int,
    var c1: Int,
    var c2: Int,
    var enabled: Boolean = true
)

object NotifRules {
    fun all(ctx: Context): MutableList<NotifRule> {
        val out = ArrayList<NotifRule>()
        try {
            val a = JSONArray(Prefs.notifRulesJson(ctx))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(
                    NotifRule(
                        o.getString("pkg"), o.optInt("kind", 0),
                        o.optInt("c1", 0xFFE53935.toInt()), o.optInt("c2", 0xFF7B2FF7.toInt()),
                        o.optBoolean("on", true)
                    )
                )
            }
        } catch (e: Throwable) {
        }
        return out
    }

    private fun save(ctx: Context, list: List<NotifRule>) {
        val a = JSONArray()
        for (r in list) {
            val o = JSONObject()
            o.put("pkg", r.pkg)
            o.put("kind", r.kind)
            o.put("c1", r.c1)
            o.put("c2", r.c2)
            o.put("on", r.enabled)
            a.put(o)
        }
        Prefs.setNotifRulesJson(ctx, a.toString())
    }

    fun find(ctx: Context, pkg: String): NotifRule? = all(ctx).firstOrNull { it.pkg == pkg }

    fun put(ctx: Context, rule: NotifRule) {
        val list = all(ctx)
        val i = list.indexOfFirst { it.pkg == rule.pkg }
        if (i >= 0) list[i] = rule else list.add(rule)
        save(ctx, list)
    }

    fun remove(ctx: Context, pkg: String) {
        save(ctx, all(ctx).filter { it.pkg != pkg })
    }
}

/** Plays a notification effect on the ring, then hands the ring back to whatever it was doing. */
object NotifPlayer {
    private const val PERIOD_MS = 1800L

    @Volatile
    private var rule: NotifRule? = null

    @Volatile
    private var until = 0L
    private var restoreOff = false
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private lateinit var app: Context

    fun active(): Boolean = rule != null && SystemClock.elapsedRealtime() < until

    private val loop = object : Runnable {
        override fun run() {
            val r = rule
            val now = SystemClock.elapsedRealtime()
            if (r == null || now >= until) {
                rule = null
                if (restoreOff && !MusicPlayer.active()) {
                    LightsBinder.setColor(0, app.packageName)
                    LightsBinder.setMaster(app, false)
                }
                return
            }
            LightsBinder.setColor(Effects.render(r.kind, r.c1, r.c2, PERIOD_MS, now), app.packageName)
            handler?.postDelayed(this, 50)
        }
    }

    @Synchronized
    fun play(ctx: Context, r: NotifRule, seconds: Int) {
        app = ctx.applicationContext
        if (thread == null) {
            val t = HandlerThread("valight-notif")
            t.start()
            thread = t
            handler = Handler(t.looper)
        }
        val h = handler ?: return
        val fresh = !active()
        rule = r
        until = SystemClock.elapsedRealtime() + seconds * 1000L
        h.removeCallbacks(loop)
        h.post {
            // After a cold start the Shizuku binder can arrive a moment late: wait for it.
            var waited = 0
            while (!LightsBinder.hasPermission() && waited < 8000) {
                Thread.sleep(200)
                waited += 200
            }
            if (!LightsBinder.hasPermission()) {
                Prefs.addNotifLog(app, "Shizuku not ready, ring skipped")
                rule = null
                return@post
            }
            if (fresh) {
                restoreOff = !Prefs.alwaysOn(app)
                if (restoreOff) LightsBinder.setMaster(app, true)
            }
            loop.run()
        }
    }
}
