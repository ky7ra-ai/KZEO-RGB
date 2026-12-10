package com.kzeo.rgb

import android.content.Context
import android.graphics.Color

/** Works out which color the whole ring should show at a given moment. */
object Effects {
    fun isAuto(c: Context): Boolean = Prefs.mode(c) == 1

    /** Milliseconds between color updates: fast while animating, relaxed for a fixed color. */
    fun intervalMs(c: Context): Long = if (isAuto(c)) 50L else 200L

    fun colorAt(c: Context, nowMs: Long): Int {
        val base = Prefs.color(c)
        if (!isAuto(c)) return base
        val period = 12000L / Prefs.speed(c).coerceIn(1, 10)
        val phase = (nowMs % period).toFloat() / period
        val wave = ((1.0 - Math.cos(2.0 * Math.PI * phase)) / 2.0).toFloat()
        return when (Prefs.effect(c)) {
            1 -> {
                val k = 0.08f + 0.92f * wave
                Color.rgb(
                    (Color.red(base) * k).toInt(),
                    (Color.green(base) * k).toInt(),
                    (Color.blue(base) * k).toInt()
                )
            }
            2 -> Color.HSVToColor(floatArrayOf(phase * 360f, 1f, 1f))
            else -> {
                val b = Prefs.color2(c)
                Color.rgb(
                    lerp(Color.red(base), Color.red(b), wave),
                    lerp(Color.green(base), Color.green(b), wave),
                    lerp(Color.blue(base), Color.blue(b), wave)
                )
            }
        }
    }

    /** kind: 0 = one color, 1 = two colors, 2 = breathe, 3 = rainbow. */
    fun render(kind: Int, c1: Int, c2: Int, periodMs: Long, nowMs: Long): Int {
        val phase = (nowMs % periodMs).toFloat() / periodMs
        val wave = ((1.0 - Math.cos(2.0 * Math.PI * phase)) / 2.0).toFloat()
        return when (kind) {
            1 -> Color.rgb(
                lerp(Color.red(c1), Color.red(c2), wave),
                lerp(Color.green(c1), Color.green(c2), wave),
                lerp(Color.blue(c1), Color.blue(c2), wave)
            )
            2 -> {
                val k = 0.08f + 0.92f * wave
                Color.rgb(
                    (Color.red(c1) * k).toInt(),
                    (Color.green(c1) * k).toInt(),
                    (Color.blue(c1) * k).toInt()
                )
            }
            3 -> Color.HSVToColor(floatArrayOf(phase * 360f, 1f, 1f))
            else -> c1
        }
    }

    /** Color for the music rhythm. level is 0..1 (how loud the beat is right now). */
    fun renderMusic(kind: Int, c1: Int, c2: Int, level: Float, nowMs: Long): Int {
        val lv = level.coerceIn(0f, 1f)
        return when (kind) {
            1 -> Color.rgb(
                lerp(Color.red(c1), Color.red(c2), lv),
                lerp(Color.green(c1), Color.green(c2), lv),
                lerp(Color.blue(c1), Color.blue(c2), lv)
            )
            3 -> {
                val hue = (((nowMs % 6000L).toFloat() / 6000f) * 360f + lv * 40f) % 360f
                Color.HSVToColor(floatArrayOf(hue, 1f, 0.35f + 0.65f * lv))
            }
            else -> {
                val k = 0.08f + 0.92f * lv
                Color.rgb(
                    (Color.red(c1) * k).toInt(),
                    (Color.green(c1) * k).toInt(),
                    (Color.blue(c1) * k).toInt()
                )
            }
        }
    }

    private fun lerp(a: Int, b: Int, k: Float): Int = (a + (b - a) * k).toInt().coerceIn(0, 255)
}
