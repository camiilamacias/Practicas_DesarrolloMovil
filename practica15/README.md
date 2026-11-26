# Práctica 15: Notificaciones Locales y Push Notifications (FCM)

Aplicación Android desarrollada con **Kotlin** y **Jetpack Compose** que implementa:

- **Parte A (Notificaciones Locales):**
  - Registro de múltiples `NotificationChannel` con diferentes niveles de importancia (`IMPORTANCE_HIGH`, `IMPORTANCE_DEFAULT`, `IMPORTANCE_LOW`) más un canal dedicado para FCM (`fcm_push_channel`).
  - Interfaz en Jetpack Compose con campos personalizables y botones para disparar cada tipo de notificación local.
  - `PendingIntent` configurado con Deep Link (`practica15://local/...`) que redirige al usuario a `LocalDetailScreen` al tocar la notificación.
- **Parte B (Firebase Cloud Messaging):**
  - Integración del SDK de FCM (`com.google.firebase:firebase-messaging`) y plugin `com.google.gms.google-services`.
  - Solicitud en tiempo de ejecución del permiso `POST_NOTIFICATIONS` en Android 13+ (API 33+).
  - Obtención del **FCM Token**, impresión en Logcat (etiqueta `FCM_TOKEN`) y visualización en pantalla con botones de **Copiar** y **Refrescar**.
  - Servicio `Practica15FirebaseMessagingService` para mensajes en primer plano/data-only y manejo de extras en `MainActivity` para mensajes en segundo plano.
  - Procesamiento completo del **Data Payload** y navegación automática por **Deep Link** (`practica15://push/{screen}/{itemId}`) hacia `PushDetailScreen`.

---

## Cómo vincular con Firebase Console

1. Entra a [Firebase Console](https://console.firebase.google.com/) y crea o selecciona un proyecto.
2. Agrega una app Android con el nombre de paquete:
   ```text
   com.example.practica15
   ```
3. Descarga el archivo `google-services.json`.
4. Colócalo en:
   ```text
   practica15/app/google-services.json
   ```
   *(Nota: `google-services.json` está excluido en `.gitignore` por seguridad para no exponer credenciales en GitHub. Puedes ver el formato en `app/google-services.json.example`.)*
5. Sincroniza Gradle en Android Studio (**Sync Project with Gradle Files**) y ejecuta la app en un emulador con **Google Play Services** o dispositivo físico.

---

## Cómo probar Notificaciones Push y Deep Links

### Opción 1: Desde Firebase Console (Messaging)
1. Abre la app, concede el permiso `POST_NOTIFICATIONS` y pulsa **Copiar Token** (también aparece en Logcat filtrando por `FCM_TOKEN`).
2. En Firebase Console ve a **Messaging → Crear primera campaña → Mensajes de Firebase Notification**.
3. Ingresa **Título** y **Texto**, pulsa **Enviar mensaje de prueba** y pega el **FCM Token** copiado.
4. *(Para probar Data Payload + Deep Link)* En el paso **Opciones adicionales → Datos personalizados (Custom data)** agrega pares clave-valor, por ejemplo:
   - `screen` = `promo` *(también soporta `pedido`, `alerta`, `perfil`)*
   - `itemId` = `PROMO-50`
   - `cupon` = `ANDROID2026`
5. Envía el mensaje y toca la notificación (tanto con la app en primer plano como en segundo plano): se abrirá automáticamente la pantalla destino mostrando todo el **Data Payload** recibido.

### Opción 2: Desde Postman (FCM HTTP v1 API)
Endpoint:
```http
POST https://fcm.googleapis.com/v1/projects/<TU_PROJECT_ID>/messages:send
Authorization: Bearer <OAUTH2_ACCESS_TOKEN>
Content-Type: application/json
```
Body JSON:
```json
{
  "message": {
    "token": "<FCM_TOKEN_COPIADO_DE_LA_APP>",
    "notification": {
      "title": "¡Pedido #ORD-778 en camino!",
      "body": "Toca para ver el estado de tu pedido."
    },
    "data": {
      "screen": "pedido",
      "itemId": "ORD-778",
      "title": "Pedido #ORD-778 en camino",
      "message": "El repartidor llegará en 10 minutos.",
      "estado": "En reparto"
    }
  }
}
```

### Opción 3: Prueba rápida de Deep Link desde ADB
```bash
adb shell am start -W -a android.intent.action.VIEW -d "practica15://push/promo/PROMO-50?title=Oferta&message=50%25+OFF" com.example.practica15
```
