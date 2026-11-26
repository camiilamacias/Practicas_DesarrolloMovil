package com.example.practica15.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.practica15.MainActivity
import com.example.practica15.R
import java.util.concurrent.atomic.AtomicInteger

object NotificationHelper {
    const val CHANNEL_FCM_ID = "fcm_push_channel"
    private const val CHANNEL_FCM_NAME = "Notificaciones Push (FCM)"
    private const val CHANNEL_FCM_DESCRIPTION =
        "Mensajes remotos recibidos mediante Firebase Cloud Messaging con soporte de Deep Links."

    private val notificationIdCounter = AtomicInteger(1000)

    /**
     * Parte A: Crea y registra los canales de notificacion con sus niveles de importancia.
     */
    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                LocalChannelType.HIGH.channelId,
                LocalChannelType.HIGH.displayName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = LocalChannelType.HIGH.description
                enableVibration(true)
            },
            NotificationChannel(
                LocalChannelType.DEFAULT.channelId,
                LocalChannelType.DEFAULT.displayName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = LocalChannelType.DEFAULT.description
            },
            NotificationChannel(
                LocalChannelType.LOW.channelId,
                LocalChannelType.LOW.displayName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = LocalChannelType.LOW.description
            },
            NotificationChannel(
                CHANNEL_FCM_ID,
                CHANNEL_FCM_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_FCM_DESCRIPTION
                enableVibration(true)
            }
        )

        notificationManager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Parte A: Dispara una notificacion local con un PendingIntent asociado que redirige
     * al usuario a la pantalla de detalle local mediante Deep Link.
     */
    fun showLocalNotification(
        context: Context,
        channelType: LocalChannelType,
        title: String,
        message: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannels(context)

        val deepLinkUri = DeepLinkParser.buildLocalDeepLinkUri(
            channelType = channelType,
            title = title,
            message = message
        )

        val notificationId = notificationIdCounter.incrementAndGet()
        val pendingIntent = createDeepLinkPendingIntent(
            context = context,
            deepLinkUri = deepLinkUri,
            requestCode = notificationId
        )

        val priority = when (channelType) {
            LocalChannelType.HIGH -> NotificationCompat.PRIORITY_HIGH
            LocalChannelType.DEFAULT -> NotificationCompat.PRIORITY_DEFAULT
            LocalChannelType.LOW -> NotificationCompat.PRIORITY_LOW
        }

        val notification = NotificationCompat.Builder(context, channelType.channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    /**
     * Parte B: Muestra una notificacion visual cuando llega un mensaje FCM en primer plano
     * o un mensaje Data-Only, asociando un PendingIntent con Deep Link al destino del Data Payload.
     */
    fun showPushNotification(
        context: Context,
        pushDetail: DeepLinkTarget.PushDetail
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createNotificationChannels(context)

        val notificationId = notificationIdCounter.incrementAndGet()
        val pendingIntent = createDeepLinkPendingIntent(
            context = context,
            deepLinkUri = pushDetail.deepLinkUri,
            requestCode = notificationId
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_FCM_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(pushDetail.title)
            .setContentText(pushDetail.message)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "${pushDetail.message}\nDestino Deep Link: ${pushDetail.screen} (${pushDetail.itemId})"
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
        return true
    }

    private fun createDeepLinkPendingIntent(
        context: Context,
        deepLinkUri: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUri), context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
