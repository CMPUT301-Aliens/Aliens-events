package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.MessageController
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreMessageDB
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.model.Message
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Purpose : "Audit & Logs" (US 03.08.01 notification logs, US 03.12.01 message logs).
 * Role : Fetches notification and message logs from their controllers and shows them under an
 *        orange header with a "Notification Logs | Message Logs" toggle, Sender ID / Recipient ID
 *        filters, a text search, and white log cards.
 * Outstanding issues : The storyboard's date-range filter is not built yet.
 */
@Composable
fun AdminLogsScreen(
    controller: NotificationController = remember { NotificationController(FirestoreNotificationDB()) },
    messageController: MessageController = remember { MessageController(FirestoreMessageDB()) },
    onMenu: (() -> Unit)? = null
) {
    // Tab state: 0 = Notifications, 1 = Messages
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("Notification Logs", "Message Logs")

    var notificationLogs by remember { mutableStateOf<List<Notification>>(emptyList()) }
    var isLoadingNotifications by remember { mutableStateOf(true) }
    var notificationError by remember { mutableStateOf("") }

    var messageLogs by remember { mutableStateOf<List<Message>>(emptyList()) }
    var isLoadingMessages by remember { mutableStateOf(true) }
    var messageError by remember { mutableStateOf("") }

    var searchQuery by remember { mutableStateOf("") }
    var senderFilter by remember { mutableStateOf("") }
    var recipientFilter by remember { mutableStateOf("") }
    var selectedMessage by remember { mutableStateOf<Message?>(null) }

    LaunchedEffect(Unit) {
        controller.getAllNotificationLogs(
            onSuccess = {
                notificationLogs = it.sortedByDescending { notif -> notif.timestamp }
                isLoadingNotifications = false
            },
            onFailure = {
                notificationError = it.message ?: "Failed to load notification logs."
                isLoadingNotifications = false
            }
        )
    }
    LaunchedEffect(Unit) {
        messageController.getAllMessageLogs(
            onSuccess = {
                messageLogs = it.sortedByDescending { msg -> msg.timestamp }
                isLoadingMessages = false
            },
            onFailure = {
                messageError = it.message ?: "Failed to load message logs."
                isLoadingMessages = false
            }
        )
    }

    AppPage(
        title = "Audit & Logs",
        subtitle = "Review notifications and messages",
        onMenu = onMenu
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { PillTabs(tabs, selectedTabIndex, { selectedTabIndex = it }) }

            // ------------------------------- filters
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    AppTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = if (selectedTabIndex == 0) "Search notifications" else "Search messages",
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(senderFilter, { senderFilter = it }, "Sender ID", Modifier.weight(1f), placeholder = "All")
                        AppTextField(recipientFilter, { recipientFilter = it }, "Recipient ID", Modifier.weight(1f), placeholder = "All")
                    }
                }
            }

            when (selectedTabIndex) {
                0 -> {
                    val filtered = notificationLogs.filter { notif ->
                        (senderFilter.isBlank() || notif.senderId.contains(senderFilter.trim(), true)) &&
                                (recipientFilter.isBlank() || notif.recipientIds.any { it.contains(recipientFilter.trim(), true) }) &&
                                (searchQuery.isBlank() ||
                                        notif.senderId.contains(searchQuery, true) ||
                                        notif.recipientIds.any { it.contains(searchQuery, true) } ||
                                        notif.messageContent.contains(searchQuery, true) ||
                                        notif.type.contains(searchQuery, true))
                    }
                    when {
                        isLoadingNotifications -> item { LoadingRow() }
                        notificationError.isNotEmpty() -> item { Text(notificationError, color = MaterialTheme.colorScheme.error) }
                        filtered.isEmpty() -> item { Text("No notifications match your view.", color = MutedText) }
                        else -> items(filtered) { log ->
                            AppCard(Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatLogTime(log.timestamp), style = MaterialTheme.typography.labelSmall, color = MutedText, modifier = Modifier.weight(1f))
                                    Text(log.senderId, style = MaterialTheme.typography.labelSmall, color = MutedText)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(log.messageContent, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Sent to ${log.recipientIds.size} recipient(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedText,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (log.type.isNotBlank()) StatusChip(log.type.replaceFirstChar { it.uppercase() })
                                }
                                if (log.recipientIds.isNotEmpty()) {
                                    Text(
                                        log.recipientIds.joinToString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedText,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    val filtered = messageLogs.filter { msg ->
                        (senderFilter.isBlank() || msg.senderId.contains(senderFilter.trim(), true)) &&
                                (recipientFilter.isBlank() || msg.recipientId.contains(recipientFilter.trim(), true)) &&
                                (searchQuery.isBlank() ||
                                        msg.senderId.contains(searchQuery, true) ||
                                        msg.recipientId.contains(searchQuery, true) ||
                                        msg.reservationId.contains(searchQuery, true) ||
                                        msg.content.contains(searchQuery, true))
                    }
                    when {
                        isLoadingMessages -> item { LoadingRow() }
                        messageError.isNotEmpty() -> item { Text(messageError, color = MaterialTheme.colorScheme.error) }
                        filtered.isEmpty() -> item {
                            Text(
                                if (messageLogs.isEmpty()) "No messages have been logged yet." else "No messages match your search.",
                                color = MutedText
                            )
                        }
                        else -> items(filtered) { msg ->
                            AppCard(Modifier.fillMaxWidth(), onClick = { selectedMessage = msg }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatLogTime(msg.timestamp), style = MaterialTheme.typography.labelSmall, color = MutedText, modifier = Modifier.weight(1f))
                                    Text("${msg.senderId} to ${msg.recipientId}", style = MaterialTheme.typography.labelSmall, color = MutedText)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(4.dp))
                                Text("Reservation ${msg.reservationId}", style = MaterialTheme.typography.labelSmall, color = MutedText)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
    }

    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            containerColor = CardSurface,
            title = { Text("Message Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InfoRow("Message ID", msg.id)
                    InfoRow("Reservation ID", msg.reservationId)
                    InfoRow("Sender ID", msg.senderId)
                    InfoRow("Recipient ID", msg.recipientId)
                    InfoRow("Date sent", formatLogTime(msg.timestamp))
                    HorizontalDivider(Modifier.padding(vertical = 6.dp), color = CardBorder)
                    Text(msg.content)
                }
            },
            confirmButton = { TextButton(onClick = { selectedMessage = null }) { Text("Close", color = BrandOrangeDark) } }
        )
    }
}

/** "Oct 20, 9:12 AM" for a Date; anything else is shown as it is. */
fun formatLogTime(value: Any?): String = when (value) {
    is Date -> SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault()).format(value)
    null -> ""
    else -> value.toString()
}

@Composable
fun LoadingRow() {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = BrandOrange)
    }
}
