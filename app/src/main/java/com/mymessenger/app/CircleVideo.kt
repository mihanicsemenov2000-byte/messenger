package com.mymessenger.app

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Outline
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object CircleRepo {
    fun file(ctx: Context, id: String, b64: String): File {
        val f = File(ctx.cacheDir, "circle_$id.mp4")
        if (!f.exists() || f.length() == 0L) {
            f.writeBytes(Base64.decode(b64, Base64.DEFAULT))
        }
        return f
    }

    fun thumb(ctx: Context, id: String, b64: String): ImageBitmap? {
        return try {
            val f = file(ctx, id, b64)
            val r = MediaMetadataRetriever()
            r.setDataSource(f.absolutePath)
            val bmp = r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            r.release()
            bmp?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
}

private fun ovalOutline(): ViewOutlineProvider {
    return object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setOval(0, 0, view.width, view.height)
        }
    }
}

private fun findOwner(c: Context): LifecycleOwner? {
    var x: Context? = c
    while (x != null) {
        if (x is LifecycleOwner) return x
        x = if (x is ContextWrapper) x.baseContext else null
    }
    return null
}

@Composable
fun CircleBubble(m: MediaMsg) {
    val ctx = LocalContext.current
    var play by remember { mutableStateOf(false) }
    val thumb by produceState<ImageBitmap?>(null, m.id) {
        value = withContext(Dispatchers.IO) { CircleRepo.thumb(ctx, m.id, m.data) }
    }
    val bubble = Color(if (m.mine) ChatStyle.mine else ChatStyle.other)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start
    ) {
        Column(horizontalAlignment = if (m.mine) Alignment.End else Alignment.Start) {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .clip(CircleShape)
                    .background(bubble)
                    .clickable { play = true },
                contentAlignment = Alignment.Center
            ) {
                val t = thumb
                if (t != null) {
                    Image(
                        bitmap = t,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", color = Color.White, fontSize = 20.sp)
                }
            }
            Text(
                text = fmtDur(m.dur) + "  " + fmtTime(m.time),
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
    if (play) {
        CirclePlayerDialog(CircleRepo.file(ctx, m.id, m.data)) { play = false }
    }
}

@Composable
private fun CirclePlayerDialog(file: File, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val exo = remember { ExoPlayer.Builder(ctx).build() }
    DisposableEffect(Unit) {
        exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        exo.repeatMode = Player.REPEAT_MODE_ONE
        exo.prepare()
        exo.playWhenReady = true
        onDispose { exo.release() }
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xE6000000))
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { c ->
                    PlayerView(c).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        player = exo
                        clipToOutline = true
                        outlineProvider = ovalOutline()
                    }
                },
                modifier = Modifier.size(300.dp)
            )
        }
    }
}

@Composable
fun CircleRecorderDialog(onClose: () -> Unit, onSend: (String, Long) -> Unit) {
    val ctx = LocalContext.current
    val owner = remember { findOwner(ctx) }
    val scope = rememberCoroutineScope()
    var granted by remember {
        mutableStateOf(
            ctx.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED &&
                ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var active by remember { mutableStateOf<Recording?>(null) }
    var secs by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val cancelFlag = remember { booleanArrayOf(false) }
    val providerHolder = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    val cameraHolder = remember { arrayOfNulls<Camera>(1) }
    var front by remember { mutableStateOf(true) }
    val lastBound = remember { arrayOfNulls<Boolean>(1) }
    var zoom by remember { mutableStateOf(0f) }

    fun applyZoom(z: Float) {
        zoom = z.coerceIn(0f, 1f)
        try { cameraHolder[0]?.cameraControl?.setLinearZoom(zoom) } catch (e: Exception) {}
    }

    fun toast(s: String) {
        Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        granted = res.isNotEmpty() && res.values.all { it }
        if (!granted) {
            toast("Нужен доступ к камере и микрофону")
            onClose()
        }
    }
    LaunchedEffect(Unit) {
        if (!granted) {
            permLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            cancelFlag[0] = true
            try { active?.stop() } catch (e: Exception) {}
            try { providerHolder[0]?.unbindAll() } catch (e: Exception) {}
        }
    }
    LaunchedEffect(active) {
        secs = 0
        while (active != null) {
            delay(1000)
            secs++
        }
    }

    fun finish(f: File, durMs: Long) {
        busy = true
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                val b = f.readBytes()
                f.delete()
                b
            }
            if (bytes.size > 740000) {
                busy = false
                toast("Слишком большой файл, запишите короче")
            } else {
                val b64 = withContext(Dispatchers.Default) {
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
                onSend(b64, durMs)
            }
        }
    }

    fun startRecording() {
        val vc = videoCapture ?: return
        val f = File(ctx.cacheDir, "rec_circle_" + System.currentTimeMillis() + ".mp4")
        val opts = FileOutputOptions.Builder(f).setDurationLimitMillis(10000L).build()
        cancelFlag[0] = false
        active = vc.output
            .prepareRecording(ctx, opts)
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(ctx)) { ev ->
                if (ev is VideoRecordEvent.Finalize) {
                    active = null
                    val okEnd = !ev.hasError() ||
                        ev.error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
                    if (cancelFlag[0]) {
                        f.delete()
                    } else if (okEnd) {
                        finish(f, ev.recordingStats.recordedDurationNanos / 1000000L)
                    } else {
                        f.delete()
                        toast("Ошибка записи")
                    }
                }
            }
    }

    fun cancelAndClose() {
        cancelFlag[0] = true
        try { active?.stop() } catch (e: Exception) {}
        onClose()
    }

    if (granted) {
        Dialog(
            onDismissRequest = { cancelAndClose() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnClickOutside = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF2000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(280.dp)) {
                        AndroidView(
                            factory = { c ->
                                val pv = PreviewView(c)
                                pv.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                pv.scaleType = PreviewView.ScaleType.FILL_CENTER
                                pv.clipToOutline = true
                                pv.outlineProvider = ovalOutline()
                                pv
                            },
                            update = { pv ->
                                val wantFront = front
                                if (lastBound[0] == wantFront) return@AndroidView
                                lastBound[0] = wantFront
                                val future = ProcessCameraProvider.getInstance(pv.context)
                                future.addListener({
                                    try {
                                        val provider = future.get()
                                        providerHolder[0] = provider
                                        val preview = Preview.Builder().build()
                                        preview.setSurfaceProvider(pv.surfaceProvider)
                                        val recorder = Recorder.Builder()
                                            .setQualitySelector(
                                                QualitySelector.from(
                                                    Quality.SD,
                                                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                                                )
                                            )
                                            .setTargetVideoEncodingBitRate(300000)
                                            .build()
                                        val vc = VideoCapture.withOutput(recorder)
                                        val sel = if (wantFront &&
                                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                                        ) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }
                                        provider.unbindAll()
                                        if (owner != null) {
                                            val cam = provider.bindToLifecycle(owner, sel, preview, vc)
                                            cameraHolder[0] = cam
                                            videoCapture = vc
                                            zoom = 0f
                                        }
                                    } catch (e: Exception) {
                                        toast("Камера недоступна")
                                    }
                                }, ContextCompat.getMainExecutor(pv.context))
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, _, g, _ ->
                                        applyZoom(zoom + (g - 1f) * 0.8f)
                                    }
                                }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.width(260.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("−", color = Color.White, fontSize = 20.sp)
                        Slider(
                            value = zoom,
                            onValueChange = { applyZoom(it) },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        Text("+", color = Color.White, fontSize = 20.sp)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = when {
                            busy -> "Отправка…"
                            active != null -> "● " + fmtDur(secs * 1000L) + " / 0:10"
                            else -> "Нажмите кнопку, запись до 10 секунд"
                        },
                        color = Color.White,
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(24.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0x33FFFFFF))
                                .clickable { cancelAndClose() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✕", color = Color.White, fontSize = 24.sp)
                        }
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(if (active == null) Color.White else Color(0xFFE53935))
                                .clickable {
                                    if (!busy) {
                                        if (active == null) startRecording() else active?.stop()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (active == null) "●" else "■",
                                color = if (active == null) Color(0xFFE53935) else Color.White,
                                fontSize = 30.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(if (active == null) 0x33FFFFFF else 0x14FFFFFF))
                                .clickable {
                                    if (active == null && !busy) {
                                        front = !front
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🔄", fontSize = 24.sp)
                        }
                    }
                }
            }
        }
    }
}
