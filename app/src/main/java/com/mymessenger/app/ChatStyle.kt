package com.mymessenger.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream

data class Preset(
    val name: String,
    val mine: Long,
    val other: Long,
    val mineText: Long,
    val otherText: Long,
    val bg: Long
)

val presets = listOf(
    Preset("Sofiks", 0xFF6C5CE7L, 0xFFE9E9F2L, 0xFFFFFFFFL, 0xFF14151AL, 0xFFF7F7FBL),
    Preset("Классика", 0xFFEFFDDEL, 0xFFFFFFFFL, 0xFF000000L, 0xFF000000L, 0xFFD6E4EEL),
    Preset("Тёмная", 0xFF2B5278L, 0xFF182533L, 0xFFFFFFFFL, 0xFFFFFFFFL, 0xFF0E1621L),
    Preset("Океан", 0xFF0EA5E9L, 0xFFE0F2FEL, 0xFFFFFFFFL, 0xFF0C4A6EL, 0xFFF0F9FFL),
    Preset("Закат", 0xFFF97316L, 0xFFFFEDD5L, 0xFFFFFFFFL, 0xFF431407L, 0xFFFFF7EDL),
    Preset("Мята", 0xFF10B981L, 0xFFD1FAE5L, 0xFFFFFFFFL, 0xFF064E3BL, 0xFFECFDF5L),
    Preset("Ночь", 0xFF7C3AEDL, 0xFF1F2937L, 0xFFFFFFFFL, 0xFFFFFFFFL, 0xFF111827L)
)

object ChatStyle {
    private const val PREFS = "sofiks_style"
    private var loaded = false

    var mine: Long by mutableStateOf(0xFF6C5CE7L)
    var other: Long by mutableStateOf(0xFFE9E9F2L)
    var mineText: Long by mutableStateOf(0xFFFFFFFFL)
    var otherText: Long by mutableStateOf(0xFF14151AL)
    var bg: Long by mutableStateOf(0xFFF7F7FBL)
    var dim: Float by mutableStateOf(0.2f)
    var bgImage: ImageBitmap? by mutableStateOf(null)

    fun init(ctx: Context) {
        if (loaded) return
        loaded = true
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        mine = sp.getLong("mine", mine)
        other = sp.getLong("other", other)
        mineText = sp.getLong("mineText", mineText)
        otherText = sp.getLong("otherText", otherText)
        bg = sp.getLong("bg", bg)
        dim = sp.getFloat("dim", dim)
        val f = File(ctx.filesDir, "chat_bg.jpg")
        if (sp.getBoolean("hasBg", false) && f.exists()) {
            bgImage = BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap()
        }
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("mine", mine)
            .putLong("other", other)
            .putLong("mineText", mineText)
            .putLong("otherText", otherText)
            .putLong("bg", bg)
            .putFloat("dim", dim)
            .putBoolean("hasBg", bgImage != null)
            .apply()
    }

    fun update(ctx: Context, block: () -> Unit) {
        block()
        save(ctx)
    }

    fun applyPreset(ctx: Context, p: Preset) {
        mine = p.mine
        other = p.other
        mineText = p.mineText
        otherText = p.otherText
        bg = p.bg
        save(ctx)
    }

    fun setPhoto(ctx: Context, uri: Uri) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return
            FileOutputStream(File(ctx.filesDir, "chat_bg.jpg")).use {
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            bgImage = bmp.asImageBitmap()
            save(ctx)
        } catch (e: Exception) {
        }
    }

    fun removePhoto(ctx: Context) {
        File(ctx.filesDir, "chat_bg.jpg").delete()
        bgImage = null
        save(ctx)
    }
}
