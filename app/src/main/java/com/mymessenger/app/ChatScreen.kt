package com.mymessenger.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class MediaMsg(
    val id: String,
    val type: String,
    val text: String,
    val data: String,
    val dur: Long,
    val mine: Boolean,
    val time: Long
)

fun fmtDur(ms: Long): String = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)

private fun docTime(d: DocumentSnapshot): Long {
    return try {
        d.getTimestamp("time", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?.toDate()?.time ?: System.currentTimeMillis()
    } catch (e: Exception) {
        System.currentTimeMillis()
    }
}

object MediaRepo {
    private fun db() = FirebaseFirestore.getInstance()

    fun listen(chatId: String, cb: (List<MediaMsg>) -> Unit): ListenerRegistration {
        val me = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        return db().collection("chats").document(chatId).collection("messages")
            .orderBy("time")
            .addSnapshotListener { snap, _ ->
                if (snap != null) {
                    cb(snap.documents.map { d ->
                        MediaMsg(
                            id = d.id,
                            type = d.getString("type") ?: "text",
                            text = d.getString("text") ?: "",
                            data = d.getString("data") ?: "",
                            dur = d.getLong("dur") ?: 0L,
                            mine = d.getString("from") == me,
                            time = docTime(d)
                        )
                    })
                }
            }
    }

    fun sendMedia(chatId: String, type: String, data: String, dur: Long, label: String) {
        val me = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val msg = hashMapOf<String, Any>(
            "text" to label,
            "from" to me,
            "time" to FieldValue.serverTimestamp(),
            "type" to type,
            "data" to data,
            "dur" to dur
        )
        db().collection("chats").document(chatId).collection("messages").add(msg)
        db().collection("chats").document(chatId).update("lastText", label)
    }

    fun encodeImage(ctx: Context, uri: Uri): String? {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) {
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
            val scale = 1280f / maxOf(bmp.width, bmp.height)
            if (scale < 1f) {
                bmp = Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * scale).toInt(),
                    (bmp.height * scale).toInt(),
                    true
                )
            }
            var q = 80
            var bytes: ByteArray
            while (true) {
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, q, out)
                bytes = out.toByteArray()
                if (bytes.size <= 600000 || q <= 30) break
                q -= 10
            }
            if (bytes.size > 700000) return null
            return Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            return null
        }
    }

    fun decodeImage(b64: String): ImageBitmap? {
        return try {
            val b = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}

@Suppress("DEPRECATION")
private fun newRecorder(ctx: Context): MediaRecorder {
    return if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()
}

class VoiceRecorder(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    private var file: File? = null
    private var startMs = 0L

    fun start(): Boolean {
        return try {
            val f = File(ctx.cacheDir, "rec_" + System.currentTimeMillis() + ".m4a")
            val r = newRecorder(ctx)
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16000)
            r.setAudioEncodingBitRate(24000)
            r.setAudioChannels(1)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            rec = r
            file = f
            startMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            try { rec?.release() } catch (e2: Exception) {}
            rec = null
            false
        }
    }

    fun stop(): Pair<File, Long>? {
        val r = rec ?: return null
        val f = file
        val dur = System.currentTimeMillis() - startMs
        rec = null
        return try {
            r.stop()
            r.release()
            if (f != null && dur > 700) Pair(f, dur) else null
        } catch (e: Exception) {
            try { r.release() } catch (e2: Exception) {}
            null
        }
    }

    fun cancel() {
        val r = rec ?: return
        rec = null
        try { r.stop() } catch (e: Exception) {}
        try { r.release() } catch (e: Exception) {}
        file?.delete()
    }
}

object VoicePlayer {
    private var mp: MediaPlayer? = null
    var playingId: String? by mutableStateOf(null)

    fun toggle(ctx: Context, id: String, b64: String) {
        if (playingId == id) {
            stop()
            return
        }
        stop()
        try {
            val f = File(ctx.cacheDir, "play_$id.m4a")
            if (!f.exists()) f.writeBytes(Base64.decode(b64, Base64.DEFAULT))
            val p = MediaPlayer()
            p.setDataSource(f.absolutePath)
            p.setOnCompletionListener { stop() }
            p.prepare()
            p.start()
            mp = p
            playingId = id
        } catch (e: Exception) {
            stop()
        }
    }

    fun stop() {
        try { mp?.stop() } catch (e: Exception) {}
        try { mp?.release() } catch (e: Exception) {}
        mp = null
        playingId = null
    }
}

@Composable
private fun BubbleFrame(mine: Boolean, pad: Dp, content: @Composable ColumnScope.() -> Unit) {
    val bubble = Color(if (mine) ChatStyle.mine else ChatStyle.other)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (mine) 18.dp else 4.dp,
                        bottomEnd = if (mine) 4.dp else 18.dp
                    )
                )
                .background(bubble)
                .padding(pad),
            content = content
        )
    }
}

@Composable
private fun ImageBubble(m: MediaMsg, onOpen: (ImageBitmap) -> Unit) {
    val img = remember(m.id) { MediaRepo.decodeImage(m.data) }
    val fg = Color(if (m.mine) ChatStyle.mineText else ChatStyle.otherText)
    BubbleFrame(m.mine, 3.dp) {
        if (img != null) {
            val ratio = (img.width.toFloat() / img.height.toFloat()).coerceIn(0.6f, 1.6f)
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(240.dp)
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable { onOpen(img) }
            )
        } else {
            Text("Фото недоступно", color = fg, modifier = Modifier.padding(8.dp))
        }
        Text(
            text = fmtTime(m.time),
            color = fg.copy(alpha = 0.65f),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.End)
                .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
        )
    }
}

@Composable
private fun VoiceBubble(m: MediaMsg) {
    val ctx = LocalContext.current
    val bubble = Color(if (m.mine) ChatStyle.mine else ChatStyle.other)
    val fg = Color(if (m.mine) ChatStyle.mineText else ChatStyle.otherText)
    val playing = VoicePlayer.playingId == m.id
    BubbleFrame(m.mine, 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(fg)
                    .clickable { VoicePlayer.toggle(ctx, m.id, m.data) },
                contentAlignment = Alignment.Center
            ) {
                Text(if (playing) "⏸" else "▶", color = bubble, fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Голосовое", color = fg, fontSize = 15.sp)
                Text(fmtDur(m.dur), color = fg.copy(alpha = 0.7f), fontSize = 13.sp)
            }
            Spacer(Modifier.width(24.dp))
        }
        Text(
            text = fmtTime(m.time),
            color = fg.copy(alpha = 0.65f),
            fontSize = 11.sp,
            modifier = Modifier.align(Alignment.End)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(chat: ChatInfo, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msgs by remember { mutableStateOf<List<MediaMsg>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var secs by remember { mutableStateOf(0) }
    var viewer by remember { mutableStateOf<ImageBitmap?>(null) }
    var circleOpen by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var stickersOpen by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val recorder = remember { VoiceRecorder(ctx) }

    DisposableEffect(chat.id) {
        val reg = MediaRepo.listen(chat.id) { msgs = it }
        onDispose {
            reg.remove()
            recorder.cancel()
            VoicePlayer.stop()
        }
    }
    LaunchedEffect(msgs.size) {
        if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1)
    }

    fun toast(s: String) {
        Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    }

    fun startRec() {
        if (recorder.start()) {
            secs = 0
            recording = true
        } else {
            toast("Не удалось начать запись")
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { ok ->
        if (ok) startRec() else toast("Нужен доступ к микрофону")
    }

    fun onMic() {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startRec()
        } else {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun finishRec(send: Boolean) {
        recording = false
        if (!send) {
            recorder.cancel()
            return
        }
        val r = recorder.stop()
        if (r == null) {
            toast("Слишком короткое сообщение")
            return
        }
        val bytes = r.first.readBytes()
        r.first.delete()
        if (bytes.size > 700000) {
            toast("Сообщение слишком длинное")
        } else {
            MediaRepo.sendMedia(
                chat.id, "voice",
                Base64.encodeToString(bytes, Base64.NO_WRAP),
                r.second, "🎤 Голосовое"
            )
        }
    }

    fun send() {
        val t = text.trim()
        if (t.isNotEmpty()) {
            ChatRepo.send(chat.id, t)
            text = ""
        }
    }

    LaunchedEffect(recording) {
        while (recording) {
            delay(1000)
            if (!recording) break
            secs++
            if (secs >= 120) finishRec(true)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val b64 = withContext(Dispatchers.Default) { MediaRepo.encodeImage(ctx, uri) }
                if (b64 == null) {
                    toast("Не удалось отправить фото")
                } else {
                    MediaRepo.sendMedia(chat.id, "image", b64, 0L, "📷 Фото")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
    ) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(CircleShape).clickable { showProfile = true }) {
                        NameAvatar(chat.otherName, 38, chat.otherUid)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        chat.otherName,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { showProfile = true }
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
            }
        )
        ChatBackground(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(msgs, key = { it.id }) { m ->
                    when (m.type) {
                        "image" -> ImageBubble(m) { viewer = it }
                        "voice" -> VoiceBubble(m)
                        "circle" -> CircleBubble(m)
                        "sticker" -> StickerBubble(m)
                                                "gif" -> GifBubble(m)
                        else -> StyledBubble(m.text, fmtTime(m.time), m.mine)
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            if (recording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { finishRec(false) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", fontSize = 20.sp)
                    }
                    Text(
                        text = "● " + fmtDur(secs * 1000L) + "   идёт запись",
                        color = Color(0xFFE53935),
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { finishRec(true) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Отправить",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("📷", fontSize = 22.sp)
                    }
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { circleOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎥", fontSize = 22.sp)
                    }
                    TextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Сообщение") },
                        trailingIcon = {
                            Text(
                                "😀",
                                fontSize = 22.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { stickersOpen = true }
                                    .padding(6.dp)
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 5,
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .padding(bottom = 4.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { if (text.isBlank()) onMic() else send() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (text.isBlank()) {
                            Text("🎤", fontSize = 20.sp)
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Отправить",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (circleOpen) {
        CircleRecorderDialog(
            onClose = { circleOpen = false },
            onSend = { b64, dur ->
                circleOpen = false
                MediaRepo.sendMedia(chat.id, "circle", b64, dur, "🎥 Видеокружок")
            }
        )
    }

        if (showProfile) {
        UserProfileDialog(chat.otherUid, chat.otherName) { showProfile = false }
    }
    if (stickersOpen) {
        StickerSheet(
            chatId = chat.id,
            onClose = { stickersOpen = false }
        )
    }
        val v = viewer
    if (v != null) {
        Dialog(
            onDismissRequest = { viewer = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { viewer = null },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = v,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                Button(
                    onClick = {
                        if (Downloads.saveImage(ctx, v)) {
                            toast("Сохранено в галерею: Pictures/Sofiks")
                        } else {
                            toast("Не удалось сохранить (нужен Android 10 или новее)")
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                ) {
                    Text("⬇ Скачать")
                }
            }
        }
    }
}
