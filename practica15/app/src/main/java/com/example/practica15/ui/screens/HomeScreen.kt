package com.example.practica15.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.practica15.fcm.FcmUiState
import com.example.practica15.fcm.FirebaseConnectionStatus
import com.example.practica15.fcm.PushMessageRepository
import com.example.practica15.notifications.DeepLinkParser
import com.example.practica15.notifications.DeepLinkTarget
import com.example.practica15.notifications.LocalChannelType
import com.example.practica15.notifications.NotificationHelper
import com.example.practica15.notifications.PushHistoryItem
import com.example.practica15.ui.theme.SuccessContainer
import com.example.practica15.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    fcmState: FcmUiState,
    onOpenPushDetail: (DeepLinkTarget.PushDetail) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    var localTitle by rememberSaveable { mutableStateOf("Recordatorio de Práctica 15") }
    var localMessage by rememberSaveable {
        mutableStateOf("Toca esta notificación para navegar a la pantalla de detalle mediante PendingIntent.")
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                if (granted) {
                    "Permiso POST_NOTIFICATIONS concedido."
                } else {
                    "Permiso denegado. Actívalo en Ajustes para recibir notificaciones."
                }
            )
        }
    }

    // Solicitar permiso de notificaciones al abrir la app en Android 13+ si aun no esta concedido
    LaunchedEffect(Unit) {
        hasPermission = NotificationHelper.hasNotificationPermission(context)
        if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun triggerLocalNotification(channelType: LocalChannelType) {
        if (!NotificationHelper.hasNotificationPermission(context)) {
            hasPermission = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Primero concede el permiso de notificaciones.")
            }
            return
        }

        val effectiveTitle = localTitle.trim().ifBlank { channelType.displayName }
        val effectiveMessage = localMessage.trim().ifBlank { channelType.description }
        val sent = NotificationHelper.showLocalNotification(
            context = context,
            channelType = channelType,
            title = effectiveTitle,
            message = effectiveMessage
        )
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                if (sent) {
                    "Notificación enviada en canal '${channelType.displayName}'. ¡Tócala para abrir el destino!"
                } else {
                    "No se pudo enviar la notificación. Verifica los permisos."
                }
            )
        }
    }

    fun triggerSimulatedPushNotification() {
        val simulatedData = mapOf(
            "screen" to "promo",
            "itemId" to "PROMO-2026",
            "title" to "¡Oferta Push + Deep Link!",
            "message" to "Toca la notificación push para abrir el destino Deep Link con Data Payload.",
            "descuento" to "50% OFF",
            "origen" to "Simulador Local FCM"
        )
        val pushDetail = DeepLinkParser.fromFcmData(
            rawData = simulatedData,
            source = "Simulación Push FCM"
        ) ?: return

        PushMessageRepository.recordPushMessage(pushDetail)
        val shown = NotificationHelper.showPushNotification(context, pushDetail)
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                if (shown) {
                    "Notificación Push simulada enviada. Tócala en la barra superior para probar el Deep Link."
                } else {
                    "Concede el permiso POST_NOTIFICATIONS para mostrar la notificación."
                }
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Práctica 15 - Notificaciones",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Locales (Channels + PendingIntent) & FCM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                PermissionStatusCard(
                    hasPermission = hasPermission,
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenSettings = {
                        val settingsIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(settingsIntent)
                    }
                )
            }

            item {
                LocalNotificationsCard(
                    title = localTitle,
                    message = localMessage,
                    onTitleChange = { localTitle = it },
                    onMessageChange = { localMessage = it },
                    onTriggerChannel = ::triggerLocalNotification
                )
            }

            item {
                FcmSectionCard(
                    fcmState = fcmState,
                    onCopyToken = { token ->
                        clipboardManager.setText(AnnotatedString(token))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("FCM Token copiado al portapapeles.")
                        }
                    },
                    onRefreshToken = {
                        PushMessageRepository.refreshFcmToken(context)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Consultando token FCM...")
                        }
                    },
                    onSimulatePushNotification = ::triggerSimulatedPushNotification,
                    onOpenDirectDeepLink = {
                        val sample = DeepLinkParser.fromFcmData(
                            rawData = mapOf(
                                "screen" to "pedido",
                                "itemId" to "ORD-4590",
                                "title" to "Pedido en camino",
                                "message" to "Tu pedido #ORD-4590 llegará en 15 minutos.",
                                "estado" to "En reparto"
                            ),
                            source = "Deep Link Directo"
                        )
                        if (sample != null) {
                            PushMessageRepository.recordPushMessage(sample)
                            onOpenPushDetail(sample)
                        }
                    }
                )
            }

            item {
                Text(
                    text = "Historial de Mensajes Push (${fcmState.history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (fcmState.history.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = "Aún no se han recibido mensajes Push en esta sesión. Envía uno desde Firebase Console, Postman o usa el botón de simulación.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(fcmState.history, key = { it.id }) { item ->
                    PushHistoryCard(
                        item = item,
                        onClick = { onOpenPushDetail(item.target) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PermissionStatusCard(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val containerColor = if (hasPermission) SuccessContainer else MaterialTheme.colorScheme.errorContainer
    val contentColor = if (hasPermission) SuccessGreen else MaterialTheme.colorScheme.onErrorContainer

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (hasPermission) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = contentColor
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasPermission) {
                            "Permiso de Notificaciones: Concedido"
                        } else {
                            "Permiso POST_NOTIFICATIONS requerido"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) requiere permiso en tiempo de ejecución."
                        } else {
                            "Android API ${Build.VERSION.SDK_INT}: permiso habilitado por defecto."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.85f)
                    )
                }
            }

            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Solicitar Permiso")
                    }
                    OutlinedButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajustes")
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalNotificationsCard(
    title: String,
    message: String,
    onTitleChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onTriggerChannel: (LocalChannelType) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Parte A: Notificaciones Locales",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Cada botón utiliza un NotificationChannel con distinto nivel de importancia y adjunta un PendingIntent que abre la pantalla de detalle al tocar la notificación.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = title,
                onValueChange = onTitleChange,
                label = { Text("Título de la notificación") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = message,
                onValueChange = onMessageChange,
                label = { Text("Mensaje de la notificación") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onTriggerChannel(LocalChannelType.HIGH) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Disparar Alerta Urgente (IMPORTANCE_HIGH)")
            }

            Button(
                onClick = { onTriggerChannel(LocalChannelType.DEFAULT) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Notifications, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Disparar Estándar (IMPORTANCE_DEFAULT)")
            }

            FilledTonalButton(
                onClick = { onTriggerChannel(LocalChannelType.LOW) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.NotificationsOff, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Disparar Silenciosa (IMPORTANCE_LOW)")
            }
        }
    }
}

@Composable
private fun FcmSectionCard(
    fcmState: FcmUiState,
    onCopyToken: (String) -> Unit,
    onRefreshToken: () -> Unit,
    onSimulatePushNotification: () -> Unit,
    onOpenDirectDeepLink: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Cloud,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Parte B: Firebase Cloud Messaging",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            // Badge de estado FCM
            val (badgeBg, badgeFg, badgeText) = when (fcmState.status) {
                FirebaseConnectionStatus.CONNECTED -> Triple(
                    SuccessContainer,
                    SuccessGreen,
                    "FCM Conectado"
                )
                FirebaseConnectionStatus.LOADING -> Triple(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer,
                    "Conectando..."
                )
                FirebaseConnectionStatus.NOT_CONFIGURED -> Triple(
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer,
                    "Falta google-services.json"
                )
                FirebaseConnectionStatus.ERROR -> Triple(
                    MaterialTheme.colorScheme.errorContainer,
                    MaterialTheme.colorScheme.onErrorContainer,
                    "Error FCM"
                )
            }

            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeText,
                    color = badgeFg,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Text(
                text = fcmState.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Contenedor del Token FCM
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp)
            ) {
                Text(
                    text = "FCM Registration Token (Logcat tag: FCM_TOKEN)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        text = fcmState.token.ifBlank {
                            "Token no disponible todavía. Agrega google-services.json en practica15/app/ y recompila."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onCopyToken(fcmState.token) },
                    enabled = fcmState.token.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copiar Token")
                }

                OutlinedButton(
                    onClick = onRefreshToken,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refrescar")
                }
            }

            HorizontalDivider()

            Text(
                text = "Claves de Data Payload soportadas (Firebase Console / Postman):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(10.dp)
            ) {
                Text(
                    text = """
                        screen: promo | pedido | alerta | perfil
                        itemId: PROMO-50 (o cualquier ID)
                        title: Título personalizado
                        message: Cuerpo del mensaje
                        deep_link: practica15://push/promo/PROMO-50 (opcional)
                    """.trimIndent(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onSimulatePushNotification,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simular Push")
                }

                OutlinedButton(
                    onClick = onOpenDirectDeepLink,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Probar Deep Link")
                }
            }
        }
    }
}

@Composable
private fun PushHistoryCard(
    item: PushHistoryItem,
    onClick: () -> Unit
) {
    val target = item.target
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.secondary
                ) {
                    Text(
                        text = "${target.screen}/${target.itemId}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = target.message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${target.source} • ${target.timestamp} • Toca para abrir Deep Link",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
