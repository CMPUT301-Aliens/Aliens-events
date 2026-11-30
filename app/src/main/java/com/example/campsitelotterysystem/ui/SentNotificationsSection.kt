package com.example.campsitelotterysystem.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.model.Notification

@Composable
fun SentNotificationsSection(ownerId: String, lotteryId : String) {
    val controller = remember {NotificationController(FirestoreNotificationDB())}
    var sent by remember {mutableStateOf<List<Notification>>(emptyList())}
    var message by remember {mutableStateOf("")}

    LaunchedEffect(ownerId, lotteryId) {
        controller.getOutgoingNotifications(
            ownerId,
            onSuccess = { all ->
                sent = all.filter {it.lotteryId == lotteryId }.sortedByDescending {it.timestamp}
            },
            onFailure = {message = "Could not load sent notifications."}
        )
    }
    Column(modifier = Modifier.padding(top=16.dp)) {
        Text("Sent Notifications", style = MaterialTheme.typography.titleMedium)
        if (message.isNotEmpty()) Text(message)
        if (sent.isEmpty() && message.isEmpty()) Text("No Notifications sent yet.")
        sent.forEach {notification ->
            Text("${formatDateTime(notification.timestamp)}: ${notification.messageContent}")
        }
    }
}

