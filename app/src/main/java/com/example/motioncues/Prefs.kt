package com.example.motioncues

import android.content.Context

object Prefs {
    private const val FILE = "motion_cues"
    const val DOT_SIZE = "dot_size"       // dp radius, 3..14
    const val OPACITY = "opacity"         // 20..100 (%)
    const val SENSITIVITY = "sensitivity" // 1..100
    const val DOT_COUNT = "dot_count"     // dots per edge, 3..12

    fun get(ctx: Context, key: String, def: Int): Int =
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(key, def)

    fun set(ctx: Context, key: String, value: Int) {
        ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(key, value).apply()
    }
}
