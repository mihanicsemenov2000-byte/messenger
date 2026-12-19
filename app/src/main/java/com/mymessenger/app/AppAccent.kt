package com.mymessenger.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object AppAccent {
    private var loaded = false
    var color: Long by mutableStateOf(0xFF6C5CE7L)

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        color = ctx.getSharedPreferences("sofiks_style", Context.MODE_PRIVATE)
            .getLong("accent", color)
    }

    fun set(ctx: Context, c: Long) {
        color = c
        ctx.getSharedPreferences("sofiks_style", Context.MODE_PRIVATE)
            .edit().putLong("accent", c).apply()
    }
}
