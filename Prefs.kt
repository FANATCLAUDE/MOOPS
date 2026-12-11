package com.pug.pet

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val K_OUTFIT = "outfit" // 0 нет, 1 военная форма, 2 деловая одежда
    const val K_CAP = "cap"
    const val K_BANANA = "banana"
    const val K_BEST = "best"

    fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("pug", Context.MODE_PRIVATE)
}
