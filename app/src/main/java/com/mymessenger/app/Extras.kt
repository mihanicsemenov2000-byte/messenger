package com.mymessenger.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

val stickerList = listOf(
    "😀", "😂", "🤣", "😍", "🥰", "😎", "🤩", "🥳",
    "😭", "😡", "🤯", "😱", "🥺", "😴", "🤔", "🙄",
    "😇", "😈", "🤡", "💩", "👻", "💀", "👽", "🤖",
    "🔥", "💯", "❤️", "💔", "💕", "🎉", "👍", "👎",
    "👏", "🙏", "💪", "🤝", "👋", "🐶", "🐱", "🦊",
    "🐼", "🦄", "🐸", "🌈", "⭐", "🍕", "🍔", "☕",
    "🎂", "⚽", "🎮", "🚀", "🌹", "🥂", "🥲", "😖", 
)

@Suppress("DEPRECATION")
private fun webpFormat(): Bitmap.CompressFormat {
    return if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
    else Bitmap.CompressFormat.WEBP
}

private fun roundOutline(px: Float): ViewOutlineProvider {
    return object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, px)
        }
    }
}

object StickerStore {
    private fun dir(ctx: Context): File {
        val d = File(ctx.filesDir, "stickers")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun list(ctx: Context): List<File> {
        val files = dir(ctx).listFiles() ?: return emptyList()
        return files.filter { it.extension == "webp" }.sortedByDescending { it.lastModified() }
    }

    fun toBase64(f: File): String = Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)

    fun add(ctx: Context, uri: Uri): File? {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 1200 || bounds.outHeight / sample > 1200) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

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
            val scale = 512f / maxOf(bmp.width, bmp.height)
            if (scale < 1f) {
                bmp = Bitmap.createScaledBitmap(
                    bmp,
                    maxOf(1, (bmp.width * scale).toInt()),
                    maxOf(1, (bmp.height * scale).toInt()),
                    true
                )
            }
            val out = File(dir(ctx), "st_" + System.currentTimeMillis() + ".webp")
            FileOutputStream(out).use { bmp.compress(webpFormat(), 85, it) }
            if (out.length() > 600000L) {
                out.delete()
                return null
            }
            return out
        } catch (e: Exception) {
            return null
        }
    }
}

object GifTools {
    fun decode(ctx: Context, b64: String): Drawable? {
        return try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            if (Build.VERSION.SDK_INT >= 28) {
                val src = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                ImageDecoder.decodeDrawable(src)
            } else {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) BitmapDrawable(ctx.resources, bmp) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun start(d: Drawable) {
        if (Build.VERSION.SDK_INT >= 28 && d is AnimatedImageDrawable) {
            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            d.start()
        }
    }

    fun read(ctx: Context, uri: Uri): Pair<String?, String?> {
        try {
            val type = ctx.contentResolver.getType(uri)
            if (type != "image/gif") return Pair(null, "Выберите файл GIF")
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Pair(null, "Не удалось прочитать файл")
            if (bytes.size > 700000) {
                return Pair(null, "GIF слишком большой, максимум около 700 КБ")
            }
            return Pair(Base64.encodeToString(bytes, Base64.NO_WRAP), null)
        } catch (e: Exception) {
            return Pair(null, "Не удалось прочитать файл")
        }
    }
}

private fun decodeThumb(f: File): ImageBitmap? {
    return try {
        val o = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeFile(f.path, o)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerSheet(chatId: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mine by remember { mutableStateOf(StickerStore.list(ctx)) }
    var deleteTarget by remember { mutableStateOf<File?>(null) }

    fun toast(s: String) {
        Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    }

    fun sendImage(f: File) {
        MediaRepo.sendMedia(chatId, "sticker", StickerStore.toBase64(f), 1L, "🖼 Стикер")
        onClose()
    }

    val stickerPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val f = withContext(Dispatchers.Default) { StickerStore.add(ctx, uri) }
                if (f == null) {
                    toast("Не удалось создать стикер")
                } else {
                    mine = StickerStore.list(ctx)
                }
            }
        }
    }
    val gifPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { GifTools.read(ctx, uri) }
                val b64 = res.first
                if (b64 == null) {
                    toast(res.second ?: "Ошибка")
                } else {
                    MediaRepo.sendMedia(chatId, "gif", b64, 0L, "🎞 GIF")
                    onClose()
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = {
                    stickerPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Text("＋ Свой стикер")
                }
                OutlinedButton(onClick = {
                    gifPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Text("GIF из галереи")
                }
            }
            if (mine.isEmpty()) {
                Text(
                    "Нажмите «Свой стикер», выберите фото, и оно появится здесь. Долгое нажатие удаляет стикер.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                items(mine, key = { it.path }) { f ->
                    val bmp = remember(f.path) { decodeThumb(f) }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .pointerInput(f.path) {
                                detectTapGestures(
                                    onTap = { sendImage(f) },
                                    onLongPress = { deleteTarget = f }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                items(stickerList) { s ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                MediaRepo.sendMedia(chatId, "sticker", s, 0L, s + " Стикер")
                                onClose()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(s, fontSize = 52.sp)
                    }
                }
            }
        }
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить стикер?") },
            confirmButton = {
                TextButton(onClick = {
                    target.delete()
                    mine = StickerStore.list(ctx)
                    deleteTarget = null
                }) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
fun StickerBubble(m: MediaMsg) {
    val img = remember(m.id) {
        if (m.data.length > 32) MediaRepo.decodeImage(m.data) else null
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val sc by animateFloatAsState(
        targetValue = if (shown) 1f else 0.4f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "sticker"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start
    ) {
        Column(horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start) {
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(170.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .graphicsLayer {
                            scaleX = sc
                            scaleY = sc
                        }
                )
            } else {
                Text(
                    text = m.data,
                    fontSize = 88.sp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = sc
                        scaleY = sc
                    }
                )
            }
            Text(
                text = fmtTime(m.time),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x66000000))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
fun GifBubble(m: MediaMsg) {
    val ctx = LocalContext.current
    val gif = remember(m.id) { GifTools.decode(ctx, m.data) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start
    ) {
        Column(horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start) {
            if (gif != null) {
                val w = maxOf(1, gif.intrinsicWidth)
                val h = maxOf(1, gif.intrinsicHeight)
                val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.5f, 2f)
                AndroidView(
                    factory = { c ->
                        ImageView(c).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            setImageDrawable(gif)
                            clipToOutline = true
                            outlineProvider = roundOutline(16f * c.resources.displayMetrics.density)
                            GifTools.start(gif)
                        }
                    },
                    modifier = Modifier.width(220.dp).aspectRatio(ratio)
                )
            } else {
                Text("GIF недоступен", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                text = "GIF  " + fmtTime(m.time),
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x66000000))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
fun UserProfileDialog(uid: String, fallbackName: String, onClose: () -> Unit) {
    var name by remember { mutableStateOf(fallbackName) }
    var login by remember { mutableStateOf("") }
    DisposableEffect(uid) {
        val reg = FirebaseFirestore.getInstance().collection("users").document(uid)
            .addSnapshotListener { d, _ ->
                if (d != null) {
                    name = d.getString("name") ?: fallbackName
                    login = d.getString("login") ?: ""
                }
            }
        onDispose { reg.remove() }
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(Modifier.padding(4.dp)) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NameAvatar(name, 200, uid)
                    Spacer(Modifier.height(24.dp))
                    Text(name, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    if (login.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "@" + login,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
@Composable
fun AnimatedEmoji(text: String, appear: Float) {
    val kind = remember(text) { kotlin.math.abs(text.hashCode()) % 3 }
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "emoji")
    val t by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(
                durationMillis = 900 + kind * 250,
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            ),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "emojiT"
    )
    val flip = remember { androidx.compose.animation.core.Animatable(0f) }
    Text(
        text = text,
        fontSize = 88.sp,
        modifier = Modifier
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                scope.launch {
                    flip.snapTo(0f)
                    flip.animateTo(
                        360f,
                        androidx.compose.animation.core.tween(650)
                    )
                }
            }
            .graphicsLayer {
                var s = appear
                if (kind == 0) s *= 1f + 0.12f * t
                scaleX = s
                scaleY = s
                if (kind == 1) rotationZ = (t - 0.5f) * 24f
                if (kind == 2) translationY = -14f * dens * t
                rotationY = flip.value
            }
    )
}
