package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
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
    val userDB = remember { FirestoreUserDB() }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }                 // NEW: deviceId -> name
    var opened by remember { mutableStateOf<Notification?>(null) }

    LaunchedEffect(ownerId, lotteryId) {
        controller.getOutgoingNotifications(
            ownerId,
            onSuccess = { all ->
                sent = all.filter { it.lotteryId == lotteryId }.sortedByDescending { it.timestamp }
                sent.flatMap { it.recipientIds }.filter { it.isNotBlank() }.distinct().forEach { id ->
                    userDB.getUserById(
                        id,
                        onSuccess = { user ->
                            names = names + (id to (user?.name?.ifBlank { null } ?: "Guest"))
                        },
                        onFailure = {}
                    )
                }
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
            Row(Modifier.fillMaxWidth().clickable { opened = notification } .padding(vertical = 6.dp)) {
                Text(
                    formatDateTime(notification.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedText,
                    modifier = Modifier.width(120.dp)
                )
                Column(modifier = Modifier.weight(1f)) {                                      // NEW: message + "To:"
                    Text(
                        notification.messageContent,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "To: ${recipientSummary(notification.recipientIds, names)}",       // NEW: who it went to
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedText
                    )
            }
        }
    }
}
    opened?.let { n ->
        AlertDialog(
            onDismissRequest = { opened = null },
            title = { Text("Notification details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sent: ${formatDateTime(n.timestamp)}", style = MaterialTheme.typography.bodySmall)
                    Text("Type: ${n.type.ifBlank { "general" }}", style = MaterialTheme.typography.bodySmall)
                    Text("To: ${allRecipients(n.recipientIds, names)}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    Text(n.messageContent, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton(onClick = { opened = null }) { Text("Close") } }
        )
    }
}

fun recipientSummary(ids: List<String>, names: Map<String, String>): String {
    val real = ids.filter { it.isNotBlank() }
    if (real.isEmpty()) return "No recipients"
    val shown = real.take(2).map { names[it] ?: "Guest" }
    val more = real.size - shown.size
    return if (more > 0) "${shown.joinToString(", ")} and $more more" else shown.joinToString(", ")
}

fun allRecipients(ids: List<String>, names: Map<String, String>): String {
    val real = ids.filter { it.isNotBlank() }
    return if (real.isEmpty()) "No recipients" else real.joinToString(", ") { names[it] ?: "Guest" }
}