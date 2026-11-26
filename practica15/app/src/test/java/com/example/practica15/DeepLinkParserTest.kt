package com.example.practica15

import com.example.practica15.notifications.DeepLinkParser
import com.example.practica15.notifications.DeepLinkTarget
import com.example.practica15.notifications.LocalChannelType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkParserTest {

    @Test
    fun buildAndParseLocalDeepLink_preservesChannelTitleAndMessage() {
        val uri = DeepLinkParser.buildLocalDeepLinkUri(
            channelType = LocalChannelType.HIGH,
            title = "Alerta Crítica 100%",
            message = "Revisa la pantalla de destino con PendingIntent & Compose",
            timestamp = "26/11/2026 15:00:00"
        )

        val parsed = DeepLinkParser.parseUri(uri)
        assertTrue(parsed is DeepLinkTarget.LocalDetail)
        val local = parsed as DeepLinkTarget.LocalDetail
        assertEquals(LocalChannelType.HIGH.channelId, local.channelId)
        assertEquals(LocalChannelType.HIGH.displayName, local.channelName)
        assertEquals(LocalChannelType.HIGH.importanceLabel, local.importance)
        assertEquals("Alerta Crítica 100%", local.title)
        assertEquals("Revisa la pantalla de destino con PendingIntent & Compose", local.message)
        assertEquals("26/11/2026 15:00:00", local.timestamp)
    }

    @Test
    fun fromFcmData_filtersInternalKeysAndBuildsPushDeepLink() {
        val rawData = mapOf(
            "google.message_id" to "0:123456",
            "from" to "987654321",
            "screen" to "promo",
            "itemId" to "PROMO-50",
            "title" to "¡Oferta Flash!",
            "message" to "50% de descuento hoy",
            "cupon" to "MOVIL50"
        )

        val detail = DeepLinkParser.fromFcmData(rawData = rawData, source = "FCM")
        assertNotNull(detail)
        detail!!

        assertEquals("promo", detail.screen)
        assertEquals("PROMO-50", detail.itemId)
        assertEquals("¡Oferta Flash!", detail.title)
        assertEquals("50% de descuento hoy", detail.message)
        assertEquals("MOVIL50", detail.dataPayload["cupon"])
        assertFalse(detail.dataPayload.containsKey("google.message_id"))
        assertFalse(detail.dataPayload.containsKey("from"))

        val reparsed = DeepLinkParser.parseUri(detail.deepLinkUri) as? DeepLinkTarget.PushDetail
        assertNotNull(reparsed)
        assertEquals("promo", reparsed?.screen)
        assertEquals("PROMO-50", reparsed?.itemId)
        assertEquals("MOVIL50", reparsed?.dataPayload?.get("cupon"))
    }

    @Test
    fun fromFcmData_respectsExplicitDeepLinkUri() {
        val rawData = mapOf(
            "deep_link" to "practica15://push/pedido/ORD-991?title=Pedido&message=Listo",
            "repartidor" to "Carlos"
        )

        val detail = DeepLinkParser.fromFcmData(
            rawData = rawData,
            notificationTitle = "Tu pedido llegó",
            notificationBody = "Recógelo en recepción",
            source = "FCM (onMessageReceived)"
        )

        assertNotNull(detail)
        assertEquals("pedido", detail?.screen)
        assertEquals("ORD-991", detail?.itemId)
        assertEquals("Tu pedido llegó", detail?.title)
        assertEquals("Carlos", detail?.dataPayload?.get("repartidor"))
    }

    @Test
    fun parseUri_ignoresForeignSchemes() {
        assertNull(DeepLinkParser.parseUri("https://example.com/push/promo/1"))
        assertNull(DeepLinkParser.parseUri(""))
        assertNull(DeepLinkParser.parseUri(null))
    }
}
