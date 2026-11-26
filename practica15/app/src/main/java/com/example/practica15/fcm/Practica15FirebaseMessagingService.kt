package com.example.practica15.fcm

import android.util.Log
import com.example.practica15.notifications.DeepLinkParser
import com.example.practica15.notifications.NotificationHelper
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Parte B: Servicio de recepcion de mensajes de Firebase Cloud Messaging.
 * Maneja la renovacion del token FCM y el procesamiento del Data Payload en primer plano
 * y en mensajes Data-Only en segundo plano.
 */
class Practica15FirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(PushMessageRepository.TAG_TOKEN, "onNewToken recibido: $token")
        PushMessageRepository.onNewToken(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(
            PushMessageRepository.TAG_FCM,
            "Mensaje FCM recibido de: ${remoteMessage.from} | data=${remoteMessage.data} | notification=${remoteMessage.notification?.title}"
        )

        val pushDetail = DeepLinkParser.fromFcmData(
            rawData = remoteMessage.data,
            notificationTitle = remoteMessage.notification?.title,
            notificationBody = remoteMessage.notification?.body,
            source = "FCM (onMessageReceived)"
        ) ?: return

        // Guardamos el mensaje en el historial reactivo de la UI
        PushMessageRepository.recordPushMessage(pushDetail)

        // Mostramos una notificacion con PendingIntent hacia el Deep Link extraido del Data Payload
        NotificationHelper.showPushNotification(
            context = applicationContext,
            pushDetail = pushDetail
        )
    }
}
