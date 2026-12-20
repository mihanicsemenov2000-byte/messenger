package com.mymessenger.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream

object AvatarCache {
    val map = mutableStateMapOf<String, ImageBitmap?>()
    private val started = HashSet<String>()

    private fun decode(b64: String?): ImageBitmap? {
        if (b64.isNullOrEmpty()) return null
        return try {
            val b = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }

    fun request(uid: String) {
        if (uid.isEmpty() || !started.add(uid)) return
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .addSnapshotListener { d, err ->
                if (err != null) {
                    started.remove(uid)
                } else if (d != null) {
                    map[uid] = decode(d.getString("avatar"))
                }
            }
    }

    fun setMine(ctx: Context, uri: Uri) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return

            val orient = ctx.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val deg = when (orient) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (deg != 0f) {
                val m = Matrix()
                m.postRotate(deg)
                bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
            val side = minOf(bmp.width, bmp.height)
            val square = Bitmap.createBitmap(
                bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side
            )
            val small = Bitmap.createScaledBitmap(square, 256, 256, true)
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 85, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

            FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(mapOf("avatar" to b64), SetOptions.merge())
            map[uid] = small.asImageBitmap()
        } catch (e: Exception) {
            Toast.makeText(ctx, "Не удалось сменить фото", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun NameAvatar(name: String, size: Int = 52, uid: String = "") {
    LaunchedEffect(uid) { AvatarCache.request(uid) }
    val img = if (uid.isEmpty()) null else AvatarCache.map[uid]
    if (img != null) {
        Image(
            bitmap = img,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(CircleShape)
        )
    } else {
        NameAvatarOld(name, size)
    }
}
