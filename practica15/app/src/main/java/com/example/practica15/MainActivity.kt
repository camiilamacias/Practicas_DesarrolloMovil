package com.example.practica15

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.practica15.fcm.PushMessageRepository
import com.example.practica15.notifications.DeepLinkParser
import com.example.practica15.notifications.NotificationHelper
import com.example.practica15.ui.navigation.AppNavHost
import com.example.practica15.ui.theme.Practica15Theme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Garantiza canales registrados y procesa Deep Link o Data Payload si la app se abrio desde una notificacion
        NotificationHelper.createNotificationChannels(this)
        handleIncomingIntent(intent)

        setContent {
            Practica15Theme {
                AppNavHost()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    /**
     * Procesa tanto:
     * 1) Deep Links explicitos (practica15://local/... o practica15://push/...) desde PendingIntent o ADB
     * 2) Extras del Data Payload enviados por FCM cuando la app estaba en segundo plano / cerrada
     */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val deepLinkUri = intent.data?.toString()
        val parsedUriTarget = DeepLinkParser.parseUri(deepLinkUri)
        if (parsedUriTarget != null) {
            Log.d(PushMessageRepository.TAG_FCM, "Deep Link URI detectado: $deepLinkUri")
            PushMessageRepository.emitDeepLink(parsedUriTarget)
            return
        }

        val extras = intent.extras ?: return
        val rawExtras = linkedMapOf<String, String>()
        for (key in extras.keySet()) {
            val value = extras.get(key)?.toString()
            if (value != null) {
                rawExtras[key] = value
            }
        }

        val isFcmBackgroundLaunch = rawExtras.keys.any { key ->
            key.startsWith("google.") ||
                key.startsWith("gcm.") ||
                key == "screen" ||
                key == "destination" ||
                key == "destino" ||
                key == "itemId" ||
                key == "deep_link" ||
                key == "deeplink"
        }

        if (isFcmBackgroundLaunch) {
            val pushDetail = DeepLinkParser.fromFcmData(
                rawData = rawExtras,
                source = "FCM (Segundo Plano)"
            )
            if (pushDetail != null) {
                Log.d(PushMessageRepository.TAG_FCM, "Data Payload en segundo plano procesado: ${pushDetail.dataPayload}")
                PushMessageRepository.emitDeepLink(pushDetail)
            }
        }
    }
}
