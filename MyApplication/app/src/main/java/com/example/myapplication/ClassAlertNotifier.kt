package com.example.myapplication

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object ClassAlertNotifier {
    const val CHANNEL_URGENT = "urgent_hazard_alerts"
    const val CHANNEL_STANDARD = "class_weather_alerts"
    const val EXTRA_HAZARD_ID = "extra_hazard_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)

        val urgent = NotificationChannel(
            CHANNEL_URGENT,
            "Urgent Hazard Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Flood and campus closure alerts"
            enableVibration(true)
            setBypassDnd(true)
        }

        val standard = NotificationChannel(
            CHANNEL_STANDARD,
            "Class & Weather Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Rain, haze, heat/UV alerts, and 10-minute class reminders"
        }

        manager.createNotificationChannels(listOf(urgent, standard))
    }

    fun dispatchIfAllowed(
        context: Context,
        input: ClassAlertInput
    ): Boolean {
        val prefsStore = NotificationPrefsStore(context)
        val dedupeStore = AlertDedupeStore(context)

        val decision = NotificationEngine.evaluate(
            input = input,
            prefs = prefsStore.load(),
            sentKeys = dedupeStore.getAll()
        )

        if (!decision.shouldSend || dedupeStore.isDuplicate(decision.dedupeKey)) {
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureChannels(context)

        val channelId = if (decision.urgent) CHANNEL_URGENT else CHANNEL_STANDARD
        val notifId = decision.dedupeKey.hashCode()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            decision.hazardId?.let { putExtra(EXTRA_HAZARD_ID, it) }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(decision.title)
            .setContentText(decision.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(decision.message))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (decision.urgent) {
            builder
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
        } else {
            builder
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
        }

        NotificationManagerCompat.from(context).notify(notifId, builder.build())
        dedupeStore.recordSent(decision.dedupeKey)
        return true
    }
}