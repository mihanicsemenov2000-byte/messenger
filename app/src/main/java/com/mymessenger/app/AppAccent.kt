package com.mymessenger.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object AppAccent {
    private var loaded = false
    var color: Long by mutableStateOf(0xFF6C5CE7L)
    var menu: Long by mutableStateOf(0L)

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val sp = ctx.getSharedPreferences("sofiks_style", Context.MODE_PRIVATE)
        color = sp.getLong("accent", color)
        menu = sp.getLong("menu", 0L)
    }

    fun set(ctx: Context, c: Long) {
        color = c
        ctx.getSharedPreferences("sofiks_style", Context.MODE_PRIVATE)
            .edit().putLong("accent", c).apply()
    }

    fun setMenu(ctx: Context, c: Long) {
        menu = c
        ctx.getSharedPreferences("sofiks_style", Context.MODE_PRIVATE)
            .edit().putLong("menu", c).apply()
    }
}
