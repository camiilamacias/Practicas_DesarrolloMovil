package com.example.practica15

import android.app.Application
import com.example.practica15.fcm.PushMessageRepository
import com.example.practica15.notifications.NotificationHelper

class Practica15Application : Application() {
    override fun onCreate() {
        super.onCreate()
        // Parte A: Registrar todos los canales de notificacion desde el inicio de la app
        NotificationHelper.createNotificationChannels(this)
        // Parte B: Intentar obtener el token FCM si Firebase ya esta configurado
        PushMessageRepository.refreshFcmToken(this)
    }
}
