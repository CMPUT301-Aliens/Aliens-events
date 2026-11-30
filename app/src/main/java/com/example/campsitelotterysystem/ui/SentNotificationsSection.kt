package com.example.campsitelotterysystem.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.model.Notification
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults



@Composable
fun SentNotificationsSection(ownerId: String, lotteryId : String) {
    val controller = remember {NotificationController(FirestoreNotificationDB())}
    var sent by remember {mutableStateOf<List<Notification>>(emptyList())}
    var message by remember {mutableStateOf("")}
    val userDB = remember { FirestoreUserDB()}
    var names by remember {mutableStateOf<Map<String, String>>(emptyMap())}
    var opened by remember {mutableStateOf<Notification?>(null)}

    LaunchedEffect(ownerId, lotteryId) {
        controller.getOutgoingNotifications(
            ownerId,
            onSuccess = { all ->
                sent = all.filter {it.lotteryId == lotteryId }.sortedByDescending {it.timestamp}
                 sent.flatMap {it.recipientIds}.filter {it.isNotBlank()}.distinct().forEach {
                    id -> userDB.getUserById(
                        id, onSuccess = {user -> names = names + (id to (user?.name?.ifBlank{ null } ?: "Guest"))
                        },
                        onFailure = {}
                    )
                }
            },
            onFailure = {message = "Could not load sent notifications."}
        )
    }
    Column(modifier = Modifier.padding(top=16.dp)) {
        Text("Sent Notifications", style = MaterialTheme.typography.titleMedium)
        if (message.isNotEmpty()) Text(message , color = MaterialTheme.colorScheme.error)
        if (sent.isEmpty() && message.isEmpty()) Text("No Notifications sent yet.")
        sent.forEach {notification ->
            SentNotificationCard(
                notification = notification,
                recipients = recipientSummary(notification.recipientIds, names),
                onClick = {opened = notification}
            )
        }
    }
    opened?.let {n ->
        AlertDialog(
            onDismissRequest = { opened = null},
            title = {Text("Notification details")},
            text = {
                Column {
                    Text("Sent : ${formatDateTime(n.timestamp)}")
                    Text("Type : ${n.type.ifBlank {"general"}}")
                    Text("To : ${allRecipients(n.recipientIds, names)}")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(n.messageContent)
                }
            },
            confirmButton = {TextButton(onClick = {opened = null}) {Text("Close")}
            }
        )
    }
}

@Composable
fun SentNotificationCard(notification : Notification, recipients : String, onClick : () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable {onClick()},
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    )
    {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(formatDateTime(notification.timestamp), style = MaterialTheme.typography.labelMedium )
            Text("To: $recipients", style = MaterialTheme.typography.bodySmall)
            Text(notification.messageContent,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun recipientSummary(ids: List<String> , names : Map<String, String>) : String {
    val real = ids.filter {it.isNotBlank()}
    if (real.isEmpty()) return "No recipients"
    val shown = real.take(2).map {names[it] ?: "Guest"}
    val more = real.size - shown.size
    return if (more > 0) "${shown.joinToString(", ")} and $more more " else shown.joinToString(",")
}

fun allRecipients(ids : List<String> , names: Map<String , String>) : String {
    val real = ids.filter {it.isNotBlank()}
    return if (real.isEmpty()) "No recipients" else real.joinToString(", ") {names[it] ?: "Guest"}
}

