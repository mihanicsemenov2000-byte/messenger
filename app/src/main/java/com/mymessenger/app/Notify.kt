package com.mymessenger.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

object AppState {
    @Volatile
    var visible = false
}

object Downloads {
    fun saveImage(ctx: Context, img: ImageBitmap): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val bmp = img.asAndroidBitmap()
            val name = "Sofiks_" + System.currentTimeMillis() + ".jpg"
            val values = ContentValues()
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name)
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            values.put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/Sofiks"
            )
            values.put(MediaStore.Images.Media.IS_PENDING, 1)
            val uri = ctx.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
            ) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use {
                bmp.compress(Bitmap.CompressFormat.JPEG, 95, it)
            }
            val done = ContentValues()
            done.put(MediaStore.Images.Media.IS_PENDING, 0)
            ctx.contentResolver.update(uri, done, null, null)
            true
        } catch (e: Exception) {
            false
        }
    }
}

class MessageService : Service() {
    companion object {
        const val CH_SERVICE = "sofiks_service"
        const val CH_MSG = "sofiks_messages"
    }

    private var chatsReg: ListenerRegistration? = null
    private val msgRegs = ArrayList<ListenerRegistration>()
    private val watched = HashSet<String>()
    private var running = false
    private val authListener = FirebaseAuth.AuthStateListener {
        if (it.currentUser == null && running) stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        FirebaseAuth.getInstance().addAuthStateListener(authListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels()
        val n = Notification.Builder(this, CH_SERVICE)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle("Sofiks")
            .setContentText("Получение сообщений")
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        running = true
        attach()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        FirebaseAuth.getInstance().removeAuthStateListener(authListener)
        chatsReg?.remove()
        for (r in msgRegs) r.remove()
        msgRegs.clear()
        super.onDestroy()
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_SERVICE, "Фоновая работа", NotificationManager.IMPORTANCE_MIN)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_MSG, "Сообщения", NotificationManager.IMPORTANCE_HIGH)
        )
    }

    private fun openAppIntent(): PendingIntent {
        val i = Intent(this, MainActivity::class.java)
        i.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        return PendingIntent.getActivity(
            this, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun attach() {
        val me = FirebaseAuth.getInstance().currentUser?.uid ?: return
        chatsReg?.remove()
        for (r in msgRegs) r.remove()
        msgRegs.clear()
        watched.clear()
        chatsReg = FirebaseFirestore.getInstance().collection("chats")
            .whereArrayContains("members", me)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                for (d in snap.documents) {
                    if (watched.add(d.id)) {
                        val members = d.get("members") as? List<*>
                        val other = members?.firstOrNull { it != me } as? String
                        @Suppress("UNCHECKED_CAST")
                        val names = d.get("names") as? Map<String, Any?>
                        val title = (names?.get(other ?: "") as? String) ?: "Новое сообщение"
                        watchChat(me, d.id, title)
                    }
                }
            }
    }

    private fun watchChat(me: String, chatId: String, title: String) {
        var first = true
        val reg = FirebaseFirestore.getInstance().collection("chats").document(chatId)
            .collection("messages")
            .orderBy("time", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                if (first) {
                    if (!snap.metadata.isFromCache) first = false
                    return@addSnapshotListener
                }
                for (ch in snap.documentChanges) {
                    if (ch.type == DocumentChange.Type.ADDED) {
                        val d = ch.document
                        val from = d.getString("from")
                        if (from != null && from != me && !AppState.visible) {
                            val text = d.getString("text") ?: "Новое сообщение"
                            showMessage(chatId, title, text)
                        }
                    }
                }
            }
        msgRegs.add(reg)
    }

    private fun showMessage(chatId: String, title: String, text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        val n = Notification.Builder(this, CH_MSG)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .build()
        nm.notify(chatId.hashCode(), n)
    }
}
