package com.mymessenger.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UserInfo(val uid: String, val login: String, val name: String)
data class ChatInfo(
    val id: String,
    val otherUid: String,
    val otherName: String,
    val lastText: String,
    val lastTime: Long
)
data class Msg(val id: String, val text: String, val mine: Boolean, val time: Long)

fun fmtTime(ms: Long): String =
    if (ms <= 0L) "" else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

object ChatRepo {
    private val db get() = FirebaseFirestore.getInstance()
    private val me: String? get() = FirebaseAuth.getInstance().currentUser?.uid
    private val myName: String
        get() = FirebaseAuth.getInstance().currentUser?.displayName ?: ""

    private fun chatId(a: String, b: String) = if (a < b) a + "_" + b else b + "_" + a

    fun searchUsers(query: String, onResult: (List<UserInfo>) -> Unit) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            onResult(emptyList())
            return
        }
        val m = me
        db.collection("users").orderBy("login")
            .startAt(q).endAt(q + "\uf8ff").limit(20).get()
            .addOnSuccessListener { s ->
                onResult(
                    s.documents.mapNotNull { d ->
                        val u = d.getString("uid") ?: return@mapNotNull null
                        if (u == m) return@mapNotNull null
                        UserInfo(u, d.getString("login") ?: "", d.getString("name") ?: "")
                    }
                )
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun openChat(other: UserInfo, onReady: (String) -> Unit) {
        val m = me ?: return
        val id = chatId(m, other.uid)
        val data = hashMapOf(
            "members" to listOf(m, other.uid),
            "names" to hashMapOf(m to myName, other.uid to other.name)
        )
        db.collection("chats").document(id).set(data, SetOptions.merge())
            .addOnCompleteListener { onReady(id) }
    }

    fun listenChats(onChange: (List<ChatInfo>) -> Unit): ListenerRegistration? {
        val m = me ?: return null
        return db.collection("chats").whereArrayContains("members", m)
            .addSnapshotListener { s, _ ->
                if (s == null) return@addSnapshotListener
                val list = s.documents.map { d ->
                    val members = d.get("members") as? List<*> ?: emptyList<Any>()
                    val other = members.firstOrNull { it != m } as? String ?: ""
                    val names = d.get("names") as? Map<*, *>
                    ChatInfo(
                        d.id,
                        other,
                        names?.get(other) as? String ?: "?",
                        d.getString("lastText") ?: "",
                        d.getTimestamp("lastTime")?.toDate()?.time ?: 0L
                    )
                }.sortedByDescending { it.lastTime }
                onChange(list)
            }
    }

    fun listenMessages(chatId: String, onChange: (List<Msg>) -> Unit): ListenerRegistration {
        val m = me
        return db.collection("chats").document(chatId).collection("messages")
            .orderBy("time")
            .addSnapshotListener { s, _ ->
                if (s == null) return@addSnapshotListener
                onChange(
                    s.documents.map { d ->
                        Msg(
                            d.id,
                            d.getString("text") ?: "",
                            d.getString("from") == m,
                            d.getTimestamp("time")?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                )
            }
    }

    fun send(chatId: String, text: String) {
        val m = me ?: return
        val ref = db.collection("chats").document(chatId)
        ref.collection("messages").add(
            hashMapOf(
                "text" to text,
                "from" to m,
                "time" to FieldValue.serverTimestamp()
            )
        )
        ref.update(
            mapOf(
                "lastText" to text,
                "lastTime" to FieldValue.serverTimestamp()
            )
        )
    }
}
