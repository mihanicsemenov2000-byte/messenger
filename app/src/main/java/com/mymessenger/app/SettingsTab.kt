package com.mymessenger.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth

private val palette = listOf(
    0xFFFFFFFFL, 0xFF000000L, 0xFFF7F7FBL, 0xFFE9E9F2L, 0xFFEFFDDEL,
    0xFFD6E4EEL, 0xFF6C5CE7L, 0xFF8B5CF6L, 0xFF2B7CE9L, 0xFF0EA5E9L,
    0xFF10B981L, 0xFF84CC16L, 0xFFFACC15L, 0xFFF97316L, 0xFFEF4444L,
    0xFFEC4899L, 0xFF2B5278L, 0xFF182533L, 0xFF1F2937L, 0xFF0E1621L
)

private val accentPalette = listOf(
    0xFF6C5CE7L, 0xFF8B5CF6L, 0xFF2B7CE9L, 0xFF0EA5E9L, 0xFF10B981L,
    0xFF84CC16L, 0xFFF97316L, 0xFFEF4444L, 0xFFEC4899L, 0xFF2B5278L
)

@Composable
private fun ColorRow(
    title: String,
    current: Long,
    colors: List<Long> = palette,
    onPick: (Long) -> Unit
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(title, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp))
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            colors.forEach { c ->
                val selected = c == current
                Box(
                    Modifier
                        .padding(4.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .border(
                            if (selected) 3.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            CircleShape
                        )
                        .clickable { onPick(c) }
                )
            }
        }
    }
}

@Composable
private fun PresetCard(p: Preset, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(width = 84.dp, height = 60.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(p.bg))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
        ) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(width = 40.dp, height = 14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(p.other))
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(width = 40.dp, height = 14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(p.mine))
            )
        }
        Text(p.name, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun SettingsTab(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    var page by remember { mutableStateOf(0) }
    if (page == 1) {
        BackHandler { page = 0 }
        ThemesScreen(dark, onDarkChange) { page = 0 }
    } else {
        SettingsMain { page = 1 }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsMain(onThemes: () -> Unit) {
    val ctx = LocalContext.current
    val user = FirebaseAuth.getInstance().currentUser
    val name = user?.displayName ?: "Без имени"
    val login = user?.email?.substringBefore("@") ?: ""
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) AvatarCache.setMine(ctx, uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        TopAppBar(title = { Text("Настройки", fontWeight = FontWeight.Bold) })
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
            ) {
                NameAvatar(name, 64, user?.uid ?: "")
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("@$login", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Нажмите на фото, чтобы сменить",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            "ID: ${user?.uid ?: ""}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onThemes() }
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Темы", fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text("›", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { AuthRepo.logout() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Text("Выйти из аккаунта")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemesScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) ChatStyle.setPhoto(ctx, uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        TopAppBar(
            title = { Text("Темы", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
            }
        )

        Text(
            "Приложение",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Тёмная тема", Modifier.weight(1f))
            Switch(checked = dark, onCheckedChange = onDarkChange)
        }
        ColorRow("Цвет приложения", AppAccent.color, accentPalette) {
            AppAccent.set(ctx, it)          
        }
        ColorRow(
            "Цвет нижнего меню",
            AppAccent.menu,
            listOf(
                0xFF000000L, 0xFF1F2937L, 0xFF182533L, 0xFFFFFFFFL, 0xFFE9E9F2L,
                0xFF6C5CE7L, 0xFF2B7CE9L, 0xFF10B981L, 0xFFF97316L, 0xFFEC4899L
            )
        ) {
            AppAccent.setMenu(ctx, it)
        }
        TextButton(
            onClick = { AppAccent.setMenu(ctx, 0L) },
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text("Меню как у темы")
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
        Text(
            "Оформление чата",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
        )

        ChatBackground(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(170.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            Column(
                Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StyledBubble("Привет! Как дела?", "12:01", false)
                StyledBubble("Отлично, смотри мой новый чат", "12:02", true)
            }
        }

        Text(
            "Готовые темы",
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp)
        ) {
            presets.forEach { p ->
                PresetCard(p) { ChatStyle.applyPreset(ctx, p) }
            }
        }

        Spacer(Modifier.height(12.dp))
        ColorRow("Мои сообщения", ChatStyle.mine) {
            ChatStyle.update(ctx) { ChatStyle.mine = it }
        }
        ColorRow("Текст моих сообщений", ChatStyle.mineText) {
            ChatStyle.update(ctx) { ChatStyle.mineText = it }
        }
        ColorRow("Сообщения собеседника", ChatStyle.other) {
            ChatStyle.update(ctx) { ChatStyle.other = it }
        }
        ColorRow("Текст собеседника", ChatStyle.otherText) {
            ChatStyle.update(ctx) { ChatStyle.otherText = it }
        }
        ColorRow("Цвет фона", ChatStyle.bg) {
            ChatStyle.update(ctx) { ChatStyle.bg = it }
        }

        Text(
            "Фото на фоне чата",
            fontSize = 14.sp,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(onClick = {
                picker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }) {
                Text("Выбрать фото")
            }
            OutlinedButton(onClick = { ChatStyle.removePhoto(ctx) }) {
                Text("Убрать фото")
            }
        }
        if (ChatStyle.bgImage != null) {
            Text(
                "Затемнение фона",
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Slider(
                value = ChatStyle.dim,
                onValueChange = { ChatStyle.dim = it },
                onValueChangeFinished = { ChatStyle.save(ctx) },
                valueRange = 0f..0.7f,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                ChatStyle.applyPreset(ctx, presets[0])
                AppAccent.set(ctx, 0xFF6C5CE7L)
                                AppAccent.setMenu(ctx, 0L)
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Text("Сбросить всё")
        }
        Spacer(Modifier.height(24.dp))
    }
}
