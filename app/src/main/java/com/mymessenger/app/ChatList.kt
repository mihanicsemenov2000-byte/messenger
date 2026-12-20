package com.mymessenger.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import java.util.Calendar

private fun listTime(ms: Long): String {
    if (ms <= 0L) return ""
    val now = Calendar.getInstance()
    val t = Calendar.getInstance()
    t.timeInMillis = ms
    val same = now.get(Calendar.YEAR) == t.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == t.get(Calendar.DAY_OF_YEAR)
    if (same) return fmtTime(ms)
    val months = listOf(
        "янв.", "фев.", "мар.", "апр.", "мая", "июн.",
        "июл.", "авг.", "сен.", "окт.", "ноя.", "дек."
    )
    return t.get(Calendar.DAY_OF_MONTH).toString() + " " + months[t.get(Calendar.MONTH)]
}

@Composable
fun ChatList(
    onOpen: (ChatInfo) -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    bottomPad: Dp
) {
    var chats by remember { mutableStateOf<List<ChatInfo>>(emptyList()) }
    DisposableEffect(Unit) {
        val reg = ChatRepo.listenChats { chats = it }
        onDispose { reg?.remove() }
    }
    val user = FirebaseAuth.getInstance().currentUser
    val sorted = chats.sortedByDescending { it.lastTime }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.clip(CircleShape).clickable { onProfile() }) {
                NameAvatar(user?.displayName ?: "?", 40, user?.uid ?: "")
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "Sofiks",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onSearch) {
                Icon(Icons.Filled.Search, contentDescription = "Поиск")
            }
        }

        if (sorted.isEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Пока нет чатов. Нажмите на кнопку внизу и найдите человека по логину.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = bottomPad)) {
                items(sorted, key = { it.id }) { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(c) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NameAvatar(c.otherName, 62, c.otherUid)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    c.otherName,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    listTime(c.lastTime),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (c.lastText.isEmpty()) "Нет сообщений" else c.lastText,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
