package com.example.campsitelotterysystem.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.MessageController
import com.example.campsitelotterysystem.db.FirestoreMessageDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Message
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Purpose: Direct messaging screen between an entrant and a campsite owner (US 01.14.01, US 02.12.01),
 *          styled like the storyboard: orange header with an avatar and the other person's name,
 *          orange bubbles for their messages, white bubbles for yours, and a "Send" bar.
 * Role: Displays the conversation header, timestamped messages for a reservation, and a compose bar.
 */
class MessageActivity : ComponentActivity() {

    // get values from the screen that this screen is opened from
    companion object {
        const val EXTRA_RESERVATION_ID = "reservationId"
        const val EXTRA_RECIPIENT_ID = "recipientId"
        const val EXTRA_CURRENT_USER_ID = "currentUserId"
        const val EXTRA_HEADER_TITLE = "headerTitle"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val reservationId = intent.getStringExtra(EXTRA_RESERVATION_ID) ?: ""
        val recipientId = intent.getStringExtra(EXTRA_RECIPIENT_ID) ?: ""
        val currentUserId = intent.getStringExtra(EXTRA_CURRENT_USER_ID) ?: getCurrentUserId(this)
        val headerTitle = intent.getStringExtra(EXTRA_HEADER_TITLE) ?: "Reservation Chat"

        setContent {
            CampsiteLotterySystemTheme {
                MessageScreen(
                    reservationId = reservationId,
                    currentUserId = currentUserId,
                    recipientId = recipientId,
                    headerTitle = headerTitle,
                    onBack = { finish() }
                )
            }
        }
    }
}

@Composable
fun MessageScreen(
    reservationId: String,
    currentUserId: String,
    recipientId: String,
    headerTitle: String = "Reservation Chat",
    messageController: MessageController = remember { MessageController(FirestoreMessageDB()) },
    onBack: () -> Unit = {}
) {
    //------------------------  State Variables  --------------------
    val context = LocalContext.current
    // who is currently logged in
    val activeUserId = remember(currentUserId) { currentUserId.ifBlank { getCurrentUserId(context) } }
    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var draftText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var isSending by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val timeFormatter = remember { SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()) }

    // get all messages with this reservationId from the DB
    fun loadThread() {
        if (reservationId.isBlank()) {
            isError = true
            statusMessage = "Missing reservation ID."
            isLoading = false
            return
        }
        messageController.getMessagesForReservation(
            reservationId = reservationId,
            onSuccess = { loaded ->
                messages = loaded
                isLoading = false
            },
            onFailure = { err ->
                isError = true
                statusMessage = err.message ?: "Failed to load messages."
                isLoading = false
            }
        )
    }

    LaunchedEffect(reservationId) { loadThread() }
    // keep the newest message in view
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .imePadding()
    ) {
        // -------------------------------------- HEADER ---------------------------------------
        AppHeader(
            title = headerTitle,
            subtitle = "Reservation ${reservationId.ifBlank { "N/A" }}",
            onBack = onBack,
            trailing = { InitialsAvatar(headerTitle, size = 36.dp) }
        )

        // -------------------------------------- THREAD ---------------------------------------
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> CircularProgressIndicator(color = BrandOrange, modifier = Modifier.align(Alignment.Center))
                messages.isEmpty() -> Text(
                    "No messages yet. Send a message below to start the conversation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedText,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages) { msg ->
                        val isSentByMe = msg.senderId == activeUserId
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isSentByMe) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 14.dp, topEnd = 14.dp,
                                    bottomStart = if (isSentByMe) 14.dp else 4.dp,
                                    bottomEnd = if (isSentByMe) 4.dp else 14.dp
                                ),
                                color = if (isSentByMe) CardSurface else BrandOrange,
                                border = if (isSentByMe) androidx.compose.foundation.BorderStroke(1.dp, CardBorder) else null,
                                modifier = Modifier.widthIn(max = 280.dp)
                            ) {
                                Text(
                                    msg.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSentByMe) Charcoal else Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                timeFormatter.format(msg.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedText
                            )
                        }
                    }
                }
            }
        }

        // Sent confirmation/error feedback (US 02.12.01)
        if (statusMessage.isNotEmpty()) {
            Text(
                statusMessage,
                color = if (isError) MaterialTheme.colorScheme.error else SuccessGreen,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // -------------------------------------- COMPOSE BAR ---------------------------------------
        Surface(color = CardSurface, shadowElevation = 4.dp) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("Message $headerTitle") },
                    modifier = Modifier.weight(1f),
                    enabled = !isSending,
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = FieldSurface,
                        unfocusedContainerColor = FieldSurface,
                        disabledContainerColor = FieldSurface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        cursorColor = BrandOrangeDark
                    )
                )
                SuccessButton(
                    if (isSending) "..." else "Send",
                    {
                        val contentToSend = draftText
                        isSending = true
                        statusMessage = ""
                        isError = false

                        messageController.sendMessage(
                            senderId = activeUserId,
                            recipientId = recipientId,
                            reservationId = reservationId,
                            content = contentToSend,
                            onSuccess = {
                                draftText = ""
                                isSending = false
                                isError = false
                                statusMessage = "Message sent."
                                loadThread()
                            },
                            onInvalid = { validationMsg ->
                                isSending = false
                                isError = true
                                statusMessage = validationMsg
                            },
                            onFailure = { err ->
                                isSending = false
                                isError = true
                                statusMessage = err.message ?: "Failed to send message."
                            }
                        )
                    },
                    enabled = !isSending && draftText.isNotBlank()
                )
            }
        }
    }
}
