package com.mymessenger.app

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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NameAvatarOld(name: String, size: Int = 52) {
    val palette = listOf(
        0xFFEF5350L, 0xFFAB47BCL, 0xFF5C6BC0L, 0xFF29B6F6L,
        0xFF26A69AL, 0xFF9CCC65L, 0xFFFFA726L, 0xFFEC407AL
    )
    val c = palette[(name.hashCode() and 0x7fffffff) % palette.size]
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color(c)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(1).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size / 2.4f).sp
        )
    }
}

@Composable
fun ChatBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.background(Color(ChatStyle.bg))) {
        val img = ChatStyle.bgImage
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = ChatStyle.dim))
            )
        }
        content()
    }
}

@Composable
fun StyledBubble(text: String, time: String, mine: Boolean) {
    val bubble = Color(if (mine) ChatStyle.mine else ChatStyle.other)
    val fg = Color(if (mine) ChatStyle.mineText else ChatStyle.otherText)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Box(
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
                .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Column {
                Text(text, color = fg, fontSize = 16.sp)
                Text(
                    text = time,
                    color = fg.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsTab(onOpen: (ChatInfo) -> Unit) {
    var chats by remember { mutableStateOf<List<ChatInfo>>(emptyList()) }
    DisposableEffect(Unit) {
        val reg = ChatRepo.listenChats { chats = it }
        onDispose { reg?.remove() }
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Чаты", fontWeight = FontWeight.Bold) })
        if (chats.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Пока нет чатов. Найдите человека во вкладке «Поиск».",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn {
                items(chats, key = { it.id }) { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(c) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NameAvatar(c.otherName, 54, c.otherUid)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                c.otherName,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (c.lastText.isEmpty()) "Нет сообщений" else c.lastText,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            fmtTime(c.lastTime),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTab(onOpen: (ChatInfo) -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<UserInfo>>(emptyList()) }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Поиск", fontWeight = FontWeight.Bold) })
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it.filter { c -> !c.isWhitespace() }
                ChatRepo.searchUsers(query) { r -> results = r }
            },
            label = { Text("Логин пользователя") },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyColumn {
            items(results, key = { it.uid }) { u ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            ChatRepo.openChat(u) { id ->
                                onOpen(ChatInfo(id, u.uid, u.name, "", 0L))
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NameAvatar(chat.otherName, 38, chat.otherUid)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(u.name, fontWeight = FontWeight.Medium)
                        Text(
                            "@" + u.login,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(chat: ChatInfo, onBack: () -> Unit) {
    var msgs by remember { mutableStateOf<List<Msg>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    DisposableEffect(chat.id) {
        val reg = ChatRepo.listenMessages(chat.id) { msgs = it }
        onDispose { reg.remove() }
    }
    LaunchedEffect(msgs.size) {
        if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1)
    }

    fun send() {
        val t = text.trim()
        if (t.isNotEmpty()) {
            ChatRepo.send(chat.id, t)
            text = ""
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
                    NameAvatar(chat.otherName, 38)
                    Spacer(Modifier.width(10.dp))
                    Text(chat.otherName, fontWeight = FontWeight.SemiBold)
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
                    StyledBubble(m.text, fmtTime(m.time), m.mine)
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Сообщение") },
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
                        .clickable { send() },
                    contentAlignment = Alignment.Center
                ) {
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
