package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

object NotificationHelper {
    const val CHANNEL_ID = "reguafoco_service_channel"
    const val NOTIFICATION_ID = 48291

    const val ACTION_TOGGLE_VISIBILITY = "br.com.reguafoco.action.TOGGLE_VISIBILITY"
    const val ACTION_TOGGLE_LOCK = "br.com.reguafoco.action.TOGGLE_LOCK"
    const val ACTION_TOGGLE_MODE = "br.com.reguafoco.action.TOGGLE_MODE"
    const val ACTION_STOP = "br.com.reguafoco.action.STOP"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_name)
            val descriptionText = context.getString(R.string.notification_channel_desc)
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                setShowBadge(false)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun buildNotification(
        context: Context,
        isHidden: Boolean,
        isLocked: Boolean,
        mode: Int
    ): Notification {
        // Intent to open MainActivity when clicking notification
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingContentIntent = PendingIntent.getActivity(
            context,
            0,
            contentIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Action: Toggle Visibility
        val toggleVisibilityIntent = Intent(context, OverlayService::class.java).apply {
            action = ACTION_TOGGLE_VISIBILITY
        }
        val pendingToggleVisibility = PendingIntent.getService(
            context,
            1,
            toggleVisibilityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Action: Toggle Lock
        val toggleLockIntent = Intent(context, OverlayService::class.java).apply {
            action = ACTION_TOGGLE_LOCK
        }
        val pendingToggleLock = PendingIntent.getService(
            context,
            2,
            toggleLockIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Action: Toggle Mode
        val toggleModeIntent = Intent(context, OverlayService::class.java).apply {
            action = ACTION_TOGGLE_MODE
        }
        val pendingToggleMode = PendingIntent.getService(
            context,
            4,
            toggleModeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Action: Stop Service
        val stopIntent = Intent(context, OverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val pendingStop = PendingIntent.getService(
            context,
            3,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val visibilityActionTitle = if (isHidden) "Mostrar" else "Ocultar"
        val lockActionTitle = if (isLocked) "Desbloquear" else "Bloquear"
        
        val modeText = when (mode) {
            0 -> "Destaque"
            1 -> "Janela"
            2 -> "Ultra Foco"
            else -> "Destaque"
        }
        val lockText = if (isLocked) "Bloqueada" else "Arrastável"
        val visibilityText = if (isHidden) "Oculta" else "Visível"
        
        val notificationContent = "Modo: $modeText ($visibilityText) • $lockText"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(notificationContent)
            // Using standard android system icons for simplicity and reliability
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pendingContentIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setShowWhen(false)
            // Adding Actions
            .addAction(
                if (isHidden) android.R.drawable.ic_menu_view else android.R.drawable.ic_menu_close_clear_cancel,
                visibilityActionTitle,
                pendingToggleVisibility
            )
            .addAction(
                android.R.drawable.ic_menu_compass,
                "Mudar Modo",
                pendingToggleMode
            )
            .addAction(
                android.R.drawable.ic_menu_manage,
                lockActionTitle,
                pendingToggleLock
            )
            .addAction(
                android.R.drawable.ic_menu_delete,
                context.getString(R.string.action_close),
                pendingStop
            )
            .build()
    }
}
