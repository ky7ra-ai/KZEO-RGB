package com.kzeo.rgb

import android.content.Context
import android.graphics.Color
import java.util.Locale

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("kzeo_rgb", Context.MODE_PRIVATE)

    fun color(c: Context): Int = sp(c).getInt("color", Color.parseColor("#E53935"))
    fun setColor(c: Context, v: Int) = sp(c).edit().putInt("color", v).apply()

    fun ringOn(c: Context): Boolean = sp(c).getBoolean("ring_on", false)
    fun setRingOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("ring_on", v).apply()

    fun alwaysOn(c: Context): Boolean = sp(c).getBoolean("always_on", false)
    fun setAlwaysOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("always_on", v).apply()

    /** The name the user typed on first launch. Empty means onboarding is still needed. */
    fun name(c: Context): String = sp(c).getString("name", "") ?: ""
    fun setName(c: Context, v: String) = sp(c).edit().putString("name", v).apply()

    fun tourDone(c: Context): Boolean = sp(c).getBoolean("tour_done", false)
    fun setTourDone(c: Context, v: Boolean) = sp(c).edit().putBoolean("tour_done", v).apply()

    /** 0 = manual (one fixed color), 1 = auto (animated effect). */
    fun mode(c: Context): Int = sp(c).getInt("mode", 0)
    fun setMode(c: Context, v: Int) = sp(c).edit().putInt("mode", v).apply()

    /** Auto effect: 0 = two colors, 1 = breathing, 2 = rainbow. */
    fun effect(c: Context): Int = sp(c).getInt("effect", 0)
    fun setEffect(c: Context, v: Int) = sp(c).edit().putInt("effect", v).apply()

    /** Effect speed 1..10. */
    fun speed(c: Context): Int = sp(c).getInt("speed", 5)
    fun setSpeed(c: Context, v: Int) = sp(c).edit().putInt("speed", v).apply()

    fun color2(c: Context): Int = sp(c).getInt("color2", Color.parseColor("#7B2FF7"))
    fun setColor2(c: Context, v: Int) = sp(c).edit().putInt("color2", v).apply()

    /** "id" or "en". Defaults to the phone's language. */
    fun lang(c: Context): String {
        val saved = sp(c).getString("lang", null)
        if (saved != null) return saved
        val l = Locale.getDefault().language
        return if (l == "in" || l == "id") "id" else "en"
    }

    fun setLang(c: Context, v: String) = sp(c).edit().putString("lang", v).apply()

    /** 0 = follow system, 1 = light, 2 = dark. */
    fun theme(c: Context): Int = sp(c).getInt("theme", 0)
    fun setTheme(c: Context, v: Int) = sp(c).edit().putInt("theme", v).apply()

    /** Master switch for per-app notification lighting. */
    fun notifEnabled(c: Context): Boolean = sp(c).getBoolean("notif_on", true)
    fun setNotifEnabled(c: Context, v: Boolean) = sp(c).edit().putBoolean("notif_on", v).apply()

    /** Seconds the ring plays a notification effect. */
    fun notifSeconds(c: Context): Int = sp(c).getInt("notif_sec", 5)
    fun setNotifSeconds(c: Context, v: Int) = sp(c).edit().putInt("notif_sec", v).apply()

    fun notifRulesJson(c: Context): String = sp(c).getString("notif_rules", "[]") ?: "[]"
    fun setNotifRulesJson(c: Context, v: String) = sp(c).edit().putString("notif_rules", v).apply()

    /** Last few notification-light events, newest first (for troubleshooting). */
    fun notifLog(c: Context): String = sp(c).getString("notif_log", "") ?: ""
    fun addNotifLog(c: Context, line: String) {
        val t = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(java.util.Date())
        val old = notifLog(c).split("\n").filter { it.isNotBlank() }.take(5)
        sp(c).edit().putString("notif_log", (listOf("$t  $line") + old).joinToString("\n")).apply()
    }

    /** Music rhythm: master switch, style (1 = two colors, 2 = breathe, 3 = rainbow), colors and chosen apps. */
    fun musicOn(c: Context): Boolean = sp(c).getBoolean("music_on", false)
    fun setMusicOn(c: Context, v: Boolean) = sp(c).edit().putBoolean("music_on", v).apply()

    fun musicKind(c: Context): Int = sp(c).getInt("music_kind", 2)
    fun setMusicKind(c: Context, v: Int) = sp(c).edit().putInt("music_kind", v).apply()

    fun musicC1(c: Context): Int = sp(c).getInt("music_c1", Color.parseColor("#E53935"))
    fun setMusicC1(c: Context, v: Int) = sp(c).edit().putInt("music_c1", v).apply()

    fun musicC2(c: Context): Int = sp(c).getInt("music_c2", Color.parseColor("#7B2FF7"))
    fun setMusicC2(c: Context, v: Int) = sp(c).edit().putInt("music_c2", v).apply()

    fun musicApps(c: Context): List<String> {
        val out = ArrayList<String>()
        try {
            val a = org.json.JSONArray(sp(c).getString("music_apps", "[]") ?: "[]")
            for (i in 0 until a.length()) out.add(a.getString(i))
        } catch (e: Throwable) {
        }
        return out
    }

    fun setMusicApps(c: Context, list: List<String>) =
        sp(c).edit().putString("music_apps", org.json.JSONArray(list).toString()).apply()
}
