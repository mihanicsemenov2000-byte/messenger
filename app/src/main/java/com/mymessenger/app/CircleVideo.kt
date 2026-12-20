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
