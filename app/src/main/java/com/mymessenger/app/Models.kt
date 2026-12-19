package com.mymessenger.app

import androidx.compose.runtime.mutableStateListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Message(
    val id: Long,
    val text: String,
    val mine: Boolean,
    val time: String
)

class Chat(val id: Int, val name: String, initial: List<Message>) {
    val messages = mutableStateListOf<Message>().apply { addAll(initial) }
}

fun nowTime(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

fun sampleChats(): List<Chat> = listOf(
    Chat(1, "Алексей", listOf(
        Message(1, "Привет! Как дела?", false, "12:01"),
        Message(2, "Привет, всё отлично. Делаю свой мессенджер", true, "12:03"),
        Message(3, "Круто, жду первую версию", false, "12:04")
    )),
    Chat(2, "Мария", listOf(
        Message(4, "Не забудь про встречу в пятницу", false, "09:15")
    )),
    Chat(3, "Команда проекта", listOf(
        Message(5, "Сборка прошла успешно", false, "вчера")
    ))
)
