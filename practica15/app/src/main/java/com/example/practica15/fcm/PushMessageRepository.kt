package com.example.practica15.fcm

import android.content.Context
import android.util.Log
import com.example.practica15.notifications.DeepLinkTarget
import com.example.practica15.notifications.PushHistoryItem
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class FirebaseConnectionStatus {
    LOADING,
    CONNECTED,
    NOT_CONFIGURED,
    ERROR
}

data class FcmUiState(
    val status: FirebaseConnectionStatus = FirebaseConnectionStatus.LOADING,
    val token: String = "",
    val statusMessage: String = "Inicializando Firebase Cloud Messaging...",
    val history: List<PushHistoryItem> = emptyList()
)

object PushMessageRepository {
    const val TAG_TOKEN = "FCM_TOKEN"
    const val TAG_FCM = "PRACTICA15_FCM"

    private val _fcmState = MutableStateFlow(FcmUiState())
    val fcmState: StateFlow<FcmUiState> = _fcmState.asStateFlow()

    private val _pendingDeepLink = MutableStateFlow<DeepLinkTarget?>(null)
    val pendingDeepLink: StateFlow<DeepLinkTarget?> = _pendingDeepLink.asStateFlow()

    fun refreshFcmToken(context: Context) {
        val appContext = context.applicationContext
        val firebaseInitialized = runCatching {
            FirebaseApp.getApps(appContext).isNotEmpty() || FirebaseApp.initializeApp(appContext) != null
        }.getOrDefault(false)

        if (!firebaseInitialized) {
            Log.w(
                TAG_TOKEN,
                "Firebase no configurado todavia. Coloca google-services.json en practica15/app/ y vuelve a compilar."
            )
            _fcmState.update {
                it.copy(
                    status = FirebaseConnectionStatus.NOT_CONFIGURED,
                    token = "",
                    statusMessage = "Falta app/google-services.json. Vincula tu proyecto en Firebase Console, coloca el archivo en practica15/app/ y recompila."
                )
            }
            return
        }

        _fcmState.update {
            it.copy(
                status = FirebaseConnectionStatus.LOADING,
                statusMessage = "Obteniendo token de registro FCM..."
            )
        }

        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        val errorMsg = task.exception?.localizedMessage ?: "Error desconocido al solicitar token."
                        Log.e(TAG_TOKEN, "Error obteniendo FCM Token", task.exception)
                        _fcmState.update {
                            it.copy(
                                status = FirebaseConnectionStatus.ERROR,
                                statusMessage = "Error al obtener token FCM: $errorMsg"
                            )
                        }
                        return@addOnCompleteListener
                    }

                    val token = task.result.orEmpty()
                    onNewToken(token)
                }
        }.onFailure { throwable ->
            Log.e(TAG_TOKEN, "Excepcion inicializando FirebaseMessaging", throwable)
            _fcmState.update {
                it.copy(
                    status = FirebaseConnectionStatus.ERROR,
                    statusMessage = "No se pudo conectar con FCM: ${throwable.localizedMessage}"
                )
            }
        }
    }

    fun onNewToken(token: String) {
        if (token.isBlank()) return
        Log.d(TAG_TOKEN, "Token FCM del dispositivo: $token")
        _fcmState.update {
            it.copy(
                status = FirebaseConnectionStatus.CONNECTED,
                token = token,
                statusMessage = "Dispositivo registrado en Firebase Cloud Messaging."
            )
        }
    }

    fun recordPushMessage(pushDetail: DeepLinkTarget.PushDetail) {
        Log.d(
            TAG_FCM,
            "Push registrado -> screen=${pushDetail.screen}, itemId=${pushDetail.itemId}, data=${pushDetail.dataPayload}"
        )
        _fcmState.update { current ->
            val updatedList = listOf(PushHistoryItem(target = pushDetail)) + current.history
            current.copy(history = updatedList.take(20))
        }
    }

    fun emitDeepLink(target: DeepLinkTarget) {
        if (target is DeepLinkTarget.PushDetail) {
            val alreadyLatest = _fcmState.value.history.firstOrNull()?.target?.deepLinkUri == target.deepLinkUri
            if (!alreadyLatest) {
                recordPushMessage(target)
            }
        }
        _pendingDeepLink.value = target
    }

    fun consumeDeepLink() {
        _pendingDeepLink.value = null
    }
}
