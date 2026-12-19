package com.mymessenger.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth

@Composable
fun AuthScreen() {
    var register by rememberSaveable { mutableStateOf(false) }
    var login by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun submit() {
        error = null
        val l = login.trim().lowercase()
        if (!AuthRepo.validLogin(l)) {
            error = "Логин: 3–20 символов, латиница, цифры и _"
            return
        }
        if (register && name.isBlank()) {
            error = "Введите имя"
            return
        }
        if (password.length < 6) {
            error = "Пароль: минимум 6 символов"
            return
        }
        loading = true
        val done: (String?) -> Unit = { err ->
            loading = false
            error = err
        }
        if (register) AuthRepo.register(l, name.trim(), password, done)
        else AuthRepo.login(l, password, done)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(64.dp))
        Avatar("М", 88)
        Spacer(Modifier.height(16.dp))
        Text(
            if (register) "Создать аккаунт" else "Вход",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = login,
            onValueChange = { login = it.filter { c -> !c.isWhitespace() } },
            label = { Text("Логин") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (register) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Имя") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Пароль") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { submit() },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(if (register) "Зарегистрироваться" else "Войти")
            }
        }
        TextButton(onClick = { register = !register; error = null }) {
            Text(if (register) "Уже есть аккаунт? Войти" else "Нет аккаунта? Создать")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    val user = FirebaseAuth.getInstance().currentUser
    val name = user?.displayName ?: "Без имени"
    val login = user?.email?.substringBefore("@") ?: ""

    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Настройки", fontWeight = FontWeight.Bold) })
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(name, 64)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("@$login", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            "ID: ${user?.uid ?: ""}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Тёмная тема", Modifier.weight(1f))
            Switch(checked = dark, onCheckedChange = onDarkChange)
        }
        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { AuthRepo.logout() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Text("Выйти из аккаунта")
        }
    }
}ч
