package dev.tatarde.sono.data

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("sono", Context.MODE_PRIVATE)

    var checkinHour: Int
        get() = sp.getInt("checkin_hour", 9)
        set(v) = sp.edit().putInt("checkin_hour", v).apply()

    var checkinMinute: Int
        get() = sp.getInt("checkin_minute", 0)
        set(v) = sp.edit().putInt("checkin_minute", v).apply()

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()
}
