package com.mymessenger.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val systemDark = isSystemInDarkTheme()
    var dark by rememberSaveable { mutableStateOf(systemDark) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openChatId by rememberSaveable { mutableStateOf<String?>(null) }

    var uid by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser?.uid) }
    var chats by remember { mutableStateOf<List<Chat>>(emptyList()) }

    // Слушаем авторизацию
    DisposableEffect(Unit) {
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener {
            uid = it.currentUser?.uid
            openChatId = null
            tab = 0
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    // Слушаем чаты, когда залогинен
    DisposableEffect(uid) {
        var reg: ListenerRegistration? = null
        if (uid != null) {
            reg = ChatRepo.listenChats { list ->
                chats = list
            }
        } else {
            chats = emptyList()
        }
        onDispose { reg?.remove() }
    }

    MessengerTheme(dark) {
        val openChat = chats.firstOrNull { it.id == openChatId }

        if (uid == null) {
            AuthScreen()
        } else if (openChat != null) {
            BackHandler { openChatId = null }
            ChatScreen(
                chat = openChat,
                myUid = uid!!,
                onBack = { openChatId = null }
            )
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(Icons.Filled.Email, contentDescription = null) },
                            label = { Text("Чаты") }
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            label = { Text("Контакты") }
                        )
                        NavigationBarItem(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                            label = { Text("Настройки") }
                        )
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (tab) {
                        0 -> ChatListScreen(
                            chats = chats,
                            myUid = uid!!,
                            onOpen = { openChatId = it }
                        )
                        1 -> NewChatScreen(
                            onChatCreated = { chatId ->
                                openChatId = chatId
                                tab = 0
                            }
                        )
                        else -> ProfileSettingsScreen(dark) { dark = it }
                    }
                }
            }
        }
    }
}в
