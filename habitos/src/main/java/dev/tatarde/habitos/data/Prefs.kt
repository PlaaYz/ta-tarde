package dev.tatarde.habitos.data

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("habitos", Context.MODE_PRIVATE)
    var hour: Int
        get() = sp.getInt("hour", 21)
        set(v) = sp.edit().putInt("hour", v).apply()
    var minute: Int
        get() = sp.getInt("minute", 0)
        set(v) = sp.edit().putInt("minute", v).apply()
}
