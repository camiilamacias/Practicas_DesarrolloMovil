package com.example.practica15.notifications

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LocalChannelType(
    val channelId: String,
    val displayName: String,
    val importanceLabel: String,
    val description: String
) {
    HIGH(
        channelId = "alertas_urgentes",
        displayName = "Alertas Urgentes",
        importanceLabel = "IMPORTANCE_HIGH (Alta)",
        description = "Notificaciones críticas con sonido, vibración y aviso emergente (heads-up)."
    ),
    DEFAULT(
        channelId = "notificaciones_generales",
        displayName = "Notificaciones Generales",
        importanceLabel = "IMPORTANCE_DEFAULT (Estándar)",
        description = "Avisos y recordatorios regulares con sonido estándar."
    ),
    LOW(
        channelId = "info_silenciosa",
        displayName = "Información Silenciosa",
        importanceLabel = "IMPORTANCE_LOW (Baja / Silenciosa)",
        description = "Actualizaciones informativas sin sonido ni interrupción visual."
    )
}

sealed interface DeepLinkTarget {
    val deepLinkUri: String

    data class LocalDetail(
        val channelId: String,
        val channelName: String,
        val importance: String,
        val title: String,
        val message: String,
        val timestamp: String,
        override val deepLinkUri: String
    ) : DeepLinkTarget

    data class PushDetail(
        val screen: String,
        val itemId: String,
        val title: String,
        val message: String,
        val source: String,
        val timestamp: String,
        val dataPayload: Map<String, String>,
        override val deepLinkUri: String
    ) : DeepLinkTarget
}

data class PushHistoryItem(
    val id: Long = System.currentTimeMillis(),
    val target: DeepLinkTarget.PushDetail
)

object DeepLinkParser {
    const val SCHEME = "practica15"
    const val HOST_LOCAL = "local"
    const val HOST_PUSH = "push"

    private val INTERNAL_FCM_KEYS = setOf(
        "from",
        "collapse_key",
        "message_type",
        "profile"
    )

    fun currentTimestamp(): String {
        val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        return formatter.format(Date())
    }

    fun buildLocalDeepLinkUri(
        channelType: LocalChannelType,
        title: String,
        message: String,
        timestamp: String = currentTimestamp()
    ): String {
        val query = listOf(
            "channelName" to channelType.displayName,
            "importance" to channelType.importanceLabel,
            "title" to title,
            "message" to message,
            "timestamp" to timestamp
        ).joinToString("&") { (k, v) -> "$k=${encode(v)}" }

        return "$SCHEME://$HOST_LOCAL/${encode(channelType.channelId)}?$query"
    }

    fun buildPushDeepLinkUri(
        screen: String,
        itemId: String,
        title: String,
        message: String,
        source: String = "FCM",
        timestamp: String = currentTimestamp(),
        dataPayload: Map<String, String> = emptyMap()
    ): String {
        val normalizedScreen = screen.trim().ifBlank { "detalle" }.lowercase(Locale.ROOT)
        val normalizedItemId = itemId.trim().ifBlank { "GENERAL" }
        val encodedPayload = serializePayload(dataPayload)

        val query = listOf(
            "title" to title,
            "message" to message,
            "source" to source,
            "timestamp" to timestamp,
            "payload" to encodedPayload
        ).joinToString("&") { (k, v) -> "$k=${encode(v)}" }

        return "$SCHEME://$HOST_PUSH/${encode(normalizedScreen)}/${encode(normalizedItemId)}?$query"
    }

    fun parseUri(rawUri: String?): DeepLinkTarget? {
        if (rawUri.isNullOrBlank()) return null
        val uri = runCatching { URI(rawUri) }.getOrNull() ?: return null
        if (!uri.scheme.equals(SCHEME, ignoreCase = true)) return null

        val params = parseQueryParams(uri.rawQuery)
        val segments = uri.rawPath
            ?.split("/")
            ?.filter { it.isNotBlank() }
            ?.map { decode(it) }
            .orEmpty()

        return when (uri.host?.lowercase(Locale.ROOT)) {
            HOST_LOCAL -> {
                val channelId = segments.getOrNull(0).orEmpty().ifBlank { LocalChannelType.DEFAULT.channelId }
                val channelType = LocalChannelType.entries.find { it.channelId == channelId }
                DeepLinkTarget.LocalDetail(
                    channelId = channelId,
                    channelName = params["channelName"] ?: channelType?.displayName ?: "Canal Local",
                    importance = params["importance"] ?: channelType?.importanceLabel ?: "Estándar",
                    title = params["title"] ?: "Notificación Local",
                    message = params["message"] ?: "Notificación abierta mediante PendingIntent.",
                    timestamp = params["timestamp"] ?: currentTimestamp(),
                    deepLinkUri = rawUri
                )
            }

            HOST_PUSH -> {
                val screen = segments.getOrNull(0).orEmpty().ifBlank { "detalle" }
                val itemId = segments.getOrNull(1).orEmpty().ifBlank { "GENERAL" }
                val payloadMap = deserializePayload(params["payload"]).toMutableMap()
                if (payloadMap.isEmpty()) {
                    payloadMap["screen"] = screen
                    payloadMap["itemId"] = itemId
                }
                DeepLinkTarget.PushDetail(
                    screen = screen,
                    itemId = itemId,
                    title = params["title"] ?: "Notificación Push FCM",
                    message = params["message"] ?: "Mensaje recibido mediante Firebase Cloud Messaging.",
                    source = params["source"] ?: "Deep Link",
                    timestamp = params["timestamp"] ?: currentTimestamp(),
                    dataPayload = payloadMap,
                    deepLinkUri = rawUri
                )
            }

            else -> null
        }
    }

    /**
     * Construye un DeepLinkTarget.PushDetail a partir de un mapa Data Payload de FCM
     * (tanto desde RemoteMessage.data en primer plano como desde Intent.extras en segundo plano).
     */
    fun fromFcmData(
        rawData: Map<String, String>,
        notificationTitle: String? = null,
        notificationBody: String? = null,
        source: String = "FCM"
    ): DeepLinkTarget.PushDetail? {
        val cleanedData = filterUserPayload(rawData)
        if (cleanedData.isEmpty() && notificationTitle.isNullOrBlank() && notificationBody.isNullOrBlank()) {
            return null
        }

        // Si el Data Payload incluye una URI deep_link explicita, la respetamos y enriquecemos con el mapa completo
        val explicitDeepLink = cleanedData["deep_link"] ?: cleanedData["deeplink"] ?: cleanedData["link"]
        if (!explicitDeepLink.isNullOrBlank()) {
            val parsed = parseUri(explicitDeepLink)
            if (parsed is DeepLinkTarget.PushDetail) {
                val mergedPayload = linkedMapOf<String, String>().apply {
                    putAll(parsed.dataPayload)
                    putAll(cleanedData)
                }
                return parsed.copy(
                    title = cleanedData["title"] ?: cleanedData["titulo"] ?: notificationTitle ?: parsed.title,
                    message = cleanedData["message"] ?: cleanedData["body"] ?: cleanedData["mensaje"]
                        ?: notificationBody ?: parsed.message,
                    source = source,
                    dataPayload = mergedPayload
                )
            }
        }

        val screen = (
            cleanedData["screen"]
                ?: cleanedData["destination"]
                ?: cleanedData["destino"]
                ?: cleanedData["route"]
                ?: cleanedData["tipo"]
                ?: "detalle"
            ).trim().lowercase(Locale.ROOT)

        val itemId = (
            cleanedData["itemId"]
                ?: cleanedData["item_id"]
                ?: cleanedData["id"]
                ?: cleanedData["orderId"]
                ?: cleanedData["promoId"]
                ?: "FCM-${System.currentTimeMillis() % 10000}"
            ).trim()

        val title = cleanedData["title"]
            ?: cleanedData["titulo"]
            ?: notificationTitle
            ?: "Notificación Push ($screen)"

        val message = cleanedData["message"]
            ?: cleanedData["body"]
            ?: cleanedData["mensaje"]
            ?: notificationBody
            ?: "Datos recibidos en el Data Payload de Firebase Cloud Messaging."

        val timestamp = currentTimestamp()
        val finalPayload = linkedMapOf<String, String>().apply {
            putAll(cleanedData)
            putIfAbsent("screen", screen)
            putIfAbsent("itemId", itemId)
        }

        val uri = buildPushDeepLinkUri(
            screen = screen,
            itemId = itemId,
            title = title,
            message = message,
            source = source,
            timestamp = timestamp,
            dataPayload = finalPayload
        )

        return DeepLinkTarget.PushDetail(
            screen = screen,
            itemId = itemId,
            title = title,
            message = message,
            source = source,
            timestamp = timestamp,
            dataPayload = finalPayload,
            deepLinkUri = uri
        )
    }

    fun filterUserPayload(rawData: Map<String, String>): Map<String, String> {
        return rawData.filterKeys { key ->
            !key.startsWith("google.") &&
                !key.startsWith("gcm.") &&
                !key.startsWith("android.") &&
                key !in INTERNAL_FCM_KEYS
        }
    }

    fun serializePayload(payload: Map<String, String>): String {
        if (payload.isEmpty()) return ""
        return payload.entries.joinToString("|") { (k, v) ->
            "${encode(k)}=${encode(v)}"
        }
    }

    fun deserializePayload(serialized: String?): Map<String, String> {
        if (serialized.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        serialized.split("|").forEach { entry ->
            val separatorIndex = entry.indexOf('=')
            if (separatorIndex > 0) {
                val key = decode(entry.substring(0, separatorIndex))
                val value = decode(entry.substring(separatorIndex + 1))
                result[key] = value
            }
        }
        return result
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawQuery.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val key = decode(pair.substring(0, idx))
                val value = decode(pair.substring(idx + 1))
                result[key] = value
            }
        }
        return result
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    private fun decode(value: String): String =
        URLDecoder.decode(value, StandardCharsets.UTF_8.toString())
}
