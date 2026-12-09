package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    const val CHANNEL_OVERLAY = "hxk_overlay_channel"
    const val CHANNEL_GLOBAL_CHAT = "hxk_global_chat_channel"
    const val CHANNEL_UPDATES = "hxk_updates_channel"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val overlay = NotificationChannel(
                CHANNEL_OVERLAY,
                context.getString(R.string.overlay_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            val chat = NotificationChannel(
                CHANNEL_GLOBAL_CHAT,
                context.getString(R.string.chat_notification_channel),
                NotificationManager.IMPORTANCE_HIGH
            )
            val updates = NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.update_notification_channel),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannels(listOf(overlay, chat, updates))
        }
    }

    fun notifyGlobalChatMessage(context: Context, sender: String, preview: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            201,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_GLOBAL_CHAT)
            .setSmallIcon(R.drawable.ic_hxk_logo)
            .setContentTitle("pesan global dari ${sender.lowercase()}")
            .setContentText(preview.lowercase().take(120))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(
                (System.currentTimeMillis() % 10000).toInt() + 2000,
                notification
            )
        }
    }
}
