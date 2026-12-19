package com.mymessenger.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

object ChatRepo {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private val myUid: String?
        get() = auth.currentUser?.uid

    // Найти пользователя по логину
    fun findUserByLogin(login: String, onResult: (User?, String?) -> Unit) {
        val l = login.trim().lowercase()
        if (l.isEmpty()) {
            onResult(null, "Введите логин")
            return
        }

        db.collection("users")
            .whereEqualTo("login", l)
            .limit(1)
            .get()
            .addOnSuccessListener { snap ->
                if (snap.isEmpty) {
                    onResult(null, "Пользователь не найден")
                } else {
                    val doc = snap.documents[0]
                    val user = doc.toObject(User::class.java)?.copy(uid = doc.id)
                    onResult(user, null)
                }
            }
            .addOnFailureListener {
                onResult(null, "Ошибка поиска")
            }
    }

    // Создать или получить существующий личный чат
    fun getOrCreatePrivateChat(otherUser: User, onResult: (String?, String?) -> Unit) {
        val uid = myUid ?: run {
            onResult(null, "Не авторизован")
            return
        }

        if (uid == otherUser.uid) {
            onResult(null, "Нельзя создать чат с самим собой")
            return
        }

        // Ищем существующий чат между этими двумя
        db.collection("chats")
            .whereArrayContains("participants", uid)
            .get()
            .addOnSuccessListener { snap ->
                val existing = snap.documents.firstOrNull { doc ->
                    val participants = doc.get("participants") as? List<*>
                    participants != null && participants.contains(otherUser.uid) && participants.size == 2
                }

                if (existing != null) {
                    onResult(existing.id, null)
                    return@addOnSuccessListener
                }

                // Создаём новый
                val me = auth.currentUser
                val myLogin = me?.email?.substringBefore("@") ?: ""
                val myName = me?.displayName ?: myLogin

                val chatData = hashMapOf(
                    "participants" to listOf(uid, otherUser.uid),
                    "participantLogins" to mapOf(
                        uid to myLogin,
                        otherUser.uid to otherUser.login
                    ),
                    "participantNames" to mapOf(
                        uid to myName,
                        otherUser.uid to otherUser.name
                    ),
                    "lastMessage" to "",
                    "lastMessageTime" to null,
                    "lastSenderId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )

                db.collection("chats")
                    .add(chatData)
                    .addOnSuccessListener { onResult(it.id, null) }
                    .addOnFailureListener { onResult(null, "Не удалось создать чат") }
            }
            .addOnFailureListener {
                onResult(null, "Ошибка при поиске чата")
            }
    }

    // Слушатель списка чатов текущего пользователя
    fun listenChats(onUpdate: (List<Chat>) -> Unit): ListenerRegistration? {
        val uid = myUid ?: return null

        return db.collection("chats")
            .whereArrayContains("participants", uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) {
                    onUpdate(emptyList())
                    return@addSnapshotListener
                }

                val chats = snap.documents.mapNotNull { doc ->
                    doc.toObject(Chat::class.java)?.copy(id = doc.id)
                }
                onUpdate(chats)
            }
    }
}
