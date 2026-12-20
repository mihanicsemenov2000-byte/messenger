package com.mymessenger.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ChatStyle.init(this)
        AppAccent.init(this)
        setContent { App() }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val sp = remember { ctx.getSharedPreferences("sofiks_style", Context.MODE_PRIVATE) }
    var dark by remember { mutableStateOf(sp.getBoolean("dark", true)) }
    var loggedIn by remember { mutableStateOf(FirebaseAuth.getInstance().currentUser != null) }

    DisposableEffect(Unit) {
        val l = FirebaseAuth.AuthStateListener { loggedIn = it.currentUser != null }
        FirebaseAuth.getInstance().addAuthStateListener(l)
        onDispose { FirebaseAuth.getInstance().removeAuthStateListener(l) }
    }

    MessengerTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!loggedIn) {
                AuthScreen()
            } else {
                MainScreen(dark) {
                    dark = it
                    sp.edit().putBoolean("dark", it).apply()
                }
            }
        }
    }
}

@Composable
fun MainScreen(dark: Boolean, onDark: (Boolean) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var chat by remember { mutableStateOf<ChatInfo?>(null) }
    val open = chat

    if (open != null) {
        BackHandler { chat = null }
        ChatScreen(open) { chat = null }
    } else {
        BackHandler(enabled = tab != 0) { tab = 0 }
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> ChatList(
                    onOpen = { chat = it },
                    onSearch = { tab = 1 },
                    onProfile = { tab = 2 },
                    bottomPad = 100.dp
                )
                1 -> Box(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
                    SearchTab { chat = it }
                }
                else -> Box(Modifier.fillMaxSize().padding(bottom = 96.dp)) {
                    SettingsTab(dark, onDark)
                }
            }
            if (tab == 0) {
                FloatingActionButton(
                    onClick = { tab = 1 },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 100.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Новый чат")
                }
            }
            FloatingNav(
                tab = tab,
                onTab = { tab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun FloatingNav(tab: Int, onTab: (Int) -> Unit, modifier: Modifier) {
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            NavItem(Icons.Filled.Email, "Чаты", tab == 0) { onTab(0) }
            NavItem(Icons.Filled.Search, "Поиск", tab == 1) { onTab(1) }
            NavItem(Icons.Filled.Settings, "Настройки", tab == 2) { onTab(2) }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(92.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) cs.primaryContainer else Color.Transparent)
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
            )
        }
        Text(
            label,
            fontSize = 12.sp,
            color = if (selected) cs.onSurface else cs.onSurfaceVariant
        )
    }
}
