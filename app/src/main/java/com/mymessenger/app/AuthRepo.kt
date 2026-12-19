package com.mymessenger.app

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

object AuthRepo {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private fun toEmail(login: String) = login.trim().lowercase() + "@mymessenger.app"

    fun validLogin(login: String) =
        Regex("^[a-z0-9_]{3,20}$").matches(login.trim().lowercase())

    private fun message(e: Exception?): String = when (e) {
        is FirebaseAuthUserCollisionException -> "Этот логин уже занят"
        is FirebaseAuthWeakPasswordException -> "Пароль слишком простой"
        is FirebaseNetworkException -> "Нет соединения с интернетом"
        null -> "Неизвестная ошибка"
        else -> "Неверный логин или пароль"
    }

    fun register(login: String, name: String, password: String, onResult: (String?) -> Unit) {
        val l = login.trim().lowercase()
        auth.createUserWithEmailAndPassword(toEmail(l), password).addOnCompleteListener { t ->
            val user = t.result?.user
            if (!t.isSuccessful || user == null) {
                onResult(message(t.exception))
                return@addOnCompleteListener
            }
            val req = UserProfileChangeRequest.Builder().setDisplayName(name).build()
            user.updateProfile(req)
            val data = hashMapOf(
                "uid" to user.uid,
                "login" to l,
                "name" to name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(user.uid).set(data)
                .addOnCompleteListener { onResult(null) }
        }
    }

    fun login(login: String, password: String, onResult: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(toEmail(login), password).addOnCompleteListener { t ->
            onResult(if (t.isSuccessful) null else message(t.exception))
        }
    }

    fun logout() = auth.signOut()
}
