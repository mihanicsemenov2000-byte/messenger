package com.mymessenger.app

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.firestore.FirebaseFirestore

val stickerList = listOf(
    "😀", "😂", "🤣", "😍", "🥰", "😎", "🤩", "🥳",
    "😭", "😡", "🤯", "😱", "🥺", "😴", "🤔", "🙄",
    "😇", "😈", "🤡", "💩", "👻", "💀", "👽", "🤖",
    "🔥", "💯", "❤️", "💔", "💕", "🎉", "👍", "👎",
    "👏", "🙏", "💪", "🤝", "👋", "🐶", "🐱", "🦊",
    "🐼", "🦄", "🐸", "🌈", "⭐", "🍕", "🍔", "☕",
    "🎂", "⚽", "🎮", "🚀"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerSheet(onPick: (String) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            contentPadding = PaddingValues(12.dp)
        ) {
            items(stickerList) { s ->
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onPick(s) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(s, fontSize = 52.sp)
                }
            }
        }
    }
}

@Composable
fun StickerBubble(m: MediaMsg) {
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
            Text(
                text = m.data,
                fontSize = 88.sp,
                modifier = Modifier.graphicsLayer {
                    scaleX = sc
                    scaleY = sc
                }
            )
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
