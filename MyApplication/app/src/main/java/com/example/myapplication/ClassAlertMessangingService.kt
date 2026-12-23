package com.example.myapplication

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class ClassAlertMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        if (data.isEmpty()) return

        val classId = data["classId"].orEmpty()
        if (classId.isBlank()) return

        val keys = data["categories"]
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val input = ClassAlertInput(
            classId = classId,
            courseTitle = data["courseName"].orEmpty(),
            day = data["day"].orEmpty(),
            startTime = data["startTime"].orEmpty(),
            venue = data["venue"].orEmpty(),
            activeHazardKeys = keys,
            isTenMinReminder = data["isTenMinReminder"]?.toBooleanStrictOrNull() ?: false,
            hazardId = data["hazardId"]
        )

        ClassAlertNotifier.dispatchIfAllowed(applicationContext, input)
    }
}