package com.mymessenger.app

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

// Юзер (как хранится в Firestore)
data class User(
    val uid: String = "",
    val login: String = "",
    val name: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// Сообщение
data class Message(
    @DocumentId val id: String = "",
    val text: String = "",
    val senderId: String = "",
    val senderName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    // Для UI
    fun isMine(myUid: String) = senderId == myUid
    fun timeText(): String {
        val date = createdAt?.toDate() ?: return ""
        val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        return sdf.format(date)
    }
}

// Чат
data class Chat(
    @DocumentId val id: String = "",
    val participants: List<String> = emptyList(),          // список uid
    val participantLogins: Map<String, String> = emptyMap(), // uid -> login
    val participantNames: Map<String, String> = emptyMap(),  // uid -> name
    val lastMessage: String = "",
    val lastMessageTime: Timestamp? = null,
    val lastSenderId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    // Получить имя собеседника (для личного чата)
    fun otherName(myUid: String): String {
        val otherUid = participants.firstOrNull { it != myUid } ?: return "Чат"
        return participantNames[otherUid] ?: participantLogins[otherUid] ?: "Пользователь"
    }

    fun otherLogin(myUid: String): String {
        val otherUid = participants.firstOrNull { it != myUid } ?: return ""
        return participantLogins[otherUid] ?: ""
    }

    fun timeText(): String {
        val date = lastMessageTime?.toDate() ?: updatedAt?.toDate() ?: return ""
        val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        return sdf.format(date)
    }
}
