package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.ui.theme.*

/**
 * Purpose : "Sent Notifications Log" (US 02.10.02): every notification the owner sent for this lottery,
 *           newest first, as "time · message" rows.
 * Role : Shown inside a card at the bottom of LotteryManagementScreen.
 */
@Composable
fun SentNotificationsSection(ownerId: String, lotteryId: String) {
    val controller = remember { NotificationController(FirestoreNotificationDB()) }
    var sent by remember { mutableStateOf<List<Notification>>(emptyList()) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(ownerId, lotteryId) {
        controller.getOutgoingNotifications(
            ownerId,
            onSuccess = { all ->
                sent = all.filter { it.lotteryId == lotteryId }.sortedByDescending { it.timestamp }
            },
            onFailure = { message = "Could not load sent notifications." }
        )
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sent Notifications Log", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${sent.size} sent", style = MaterialTheme.typography.labelSmall, color = MutedText)
        }
        Spacer(Modifier.height(6.dp))
        if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        if (sent.isEmpty() && message.isEmpty()) {
            Text("No notifications sent yet.", style = MaterialTheme.typography.bodySmall, color = MutedText)
        }
        sent.forEachIndexed { i, notification ->
            if (i > 0) HorizontalDivider(color = CardBorder)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(
                    formatDateTime(notification.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText,
                    modifier = Modifier.width(120.dp)
                )
                Text(notification.messageContent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
        }
    }
}
