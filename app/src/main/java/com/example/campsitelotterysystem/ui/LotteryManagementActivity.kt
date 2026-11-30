package com.example.campsitelotterysystem.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.User
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.util.Date

/**
 * Purpose: The owner's "Waitlist & Winner Management" screen (US 02.05.01, 02.09.01, 02.10.01, 02.10.02;
 * #41, #35, #43, #34, #18).
 * Role: Opened from the lottery screen with EXTRA_CAMPSITE_ID. Loads the campsite's lottery, runs the draw
 * if registration has ended, then shows the Waitlist Overview, the Entrant List, the Broadcast Messaging
 * Tool and the Sent Notifications Log.
 * Outstanding issues: The draw can only run once registration has ended ("Run Automated Winner Draw" is
 * disabled before then). Winners are not notified automatically yet.
 */
class LotteryManagementActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CAMPSITE_ID = "campsiteId"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)
        setContent {
            CampsiteLotterySystemTheme {
                LotteryManagementScreen(campsiteId = campsiteId, onBack = { finish() })
            }
        }
    }
}

/**
 * Shows the owner's Waitlist & Winner Management screen.
 *
 * @param campsiteId the campsite whose lottery to show, or null if none was given
 * @param modifier layout changes from the screen that shows this one
 * @param onBack called by the header's back button; no back button when null
 */
@Composable
fun LotteryManagementScreen(campsiteId: String?, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }
    var lottery by remember { mutableStateOf<Lottery?>(null) }
    var entrants by remember { mutableStateOf<List<User>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val notificationController = remember { NotificationController(FirestoreNotificationDB()) }
    val context = LocalContext.current
    val ownerId = remember { getCurrentUserId(context) }
    var notificationText by remember { mutableStateOf("") }
    var sendStatus by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var isDrawing by remember { mutableStateOf(false) }
    var showAllEntrants by remember { mutableStateOf(false) }

    fun loadEntrants(current: Lottery) {
        lotteryController.getWaitlistEntrants(
            current,
            onSuccess = { users ->
                entrants = users
                isLoading = false
            },
            onFailure = { error ->
                message = "Could not load the waitlist: ${error.message}"
                isLoading = false
            }
        )
    }

    /** Runs the draw if registration has ended (it does nothing before then), then reloads the list. */
    fun drawIfReady(found: Lottery) {
        isDrawing = true
        lotteryController.drawIfReady(
            found,
            Date(),
            onSuccess = { current ->
                lottery = current
                isDrawing = false
                loadEntrants(current)
            },
            onFailure = { error ->
                message = "Could not run the draw: ${error.message}"
                isDrawing = false
                isLoading = false
            }
        )
    }

    LaunchedEffect(campsiteId) {
        if (campsiteId == null) {
            message = "No campsite was given."
            isLoading = false
            return@LaunchedEffect
        }
        lotteryController.getLotteryForCampsite(
            campsiteId,
            onSuccess = { found ->
                lottery = found
                if (found == null) {
                    message = "This campsite has no lottery yet."
                    isLoading = false
                } else {
                    drawIfReady(found)
                }
            },
            onFailure = { error ->
                message = "Could not load the lottery: ${error.message}"
                isLoading = false
            }
        )
    }

    AppPage(
        title = "Waitlist & Winner Management",
        subtitle = "Monitor entrants, trigger the draw, and send updates.",
        onBack = onBack,
        modifier = modifier
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading) LoadingRow()
            if (message.isNotEmpty()) Text(message, color = MutedText)

            lottery?.let { current ->
                val now = Date()
                val isDrawn = current.status == "drawn"
                val registrationEnded = !now.before(current.registrationEndDate)
                val winners = entrants.filter { it.deviceId in current.winners }

                // ------------------------------------------------ overview (#34)
                SectionCard("Waitlist Overview") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val capacity = current.waitlistCapacity
                        StatTile(
                            if (capacity == null) "${current.waitingList.size}" else "${current.waitingList.size} / $capacity",
                            "Total Entrants", Modifier.weight(1f),
                            caption = if (capacity == null) "No limit" else null
                        )
                        StatTile(current.numberOfWinners.toString(), "Slots to Draw", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            isDrawn -> "Draw complete · ${winners.size} winner(s) selected"
                            registrationEnded -> "Ready to draw · No winners selected"
                            else -> "Registration open until ${formatDateTime(current.registrationEndDate)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    if (current.isWaitlistFull()) {
                        Text("The waitlist is full, so no one else can join.", style = MaterialTheme.typography.bodySmall, color = BrandOrangeDark)
                    }
                    // #18: when winners can confirm their reservations.
                    Text(
                        "Booking period: ${formatDateTime(current.bookingStartDate)} to ${formatDateTime(current.bookingEndDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    if (current.isBookingOpen(now)) {
                        Text("Winners can confirm their reservations now.", style = MaterialTheme.typography.bodySmall, color = SuccessGreen)
                    }
                }

                // ------------------------------------------------ winners
                if (isDrawn) {
                    SectionCard("Winners") {
                        if (!isLoading && winners.isEmpty()) {
                            Text("No one joined the waitlist, so there are no winners.", color = MutedText)
                        }
                        winners.forEach { winner ->
                            EntrantTableRow(winner.deviceId, winner.name.ifBlank { "No name given" }, highlight = true)
                        }
                    }
                }

                // ------------------------------------------------ entrant list (US 02.09.01)
                SectionCard("Entrant List", trailing = {
                    if (entrants.size > 5) {
                        Text(
                            if (showAllEntrants) "Show less" else "View all ${entrants.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandOrangeDark,
                            modifier = Modifier.clickable { showAllEntrants = !showAllEntrants }
                        )
                    }
                }) {
                    if (entrants.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selectedIds.size == entrants.size,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) entrants.map { it.deviceId }.toSet() else emptySet()
                                },
                                colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                            )
                            Text("ID", style = MaterialTheme.typography.labelSmall, color = MutedText, modifier = Modifier.width(110.dp))
                            Text("Entrant", style = MaterialTheme.typography.labelSmall, color = MutedText)
                        }
                        HorizontalDivider(color = CardBorder)
                    }
                    val shown = if (showAllEntrants) entrants else entrants.take(5)
                    shown.forEach { entrant ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = entrant.deviceId in selectedIds,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + entrant.deviceId else selectedIds - entrant.deviceId
                                },
                                colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                            )
                            EntrantCells(entrant.deviceId, entrant.name.ifBlank { "No name given" }, highlight = entrant.deviceId in current.winners)
                        }
                    }
                    if (!isLoading && entrants.isEmpty()) {
                        Text("No entrants have joined the waitlist yet.", color = MutedText)
                    }
                    if (entrants.isNotEmpty()) {
                        Text(
                            "Showing ${shown.size} of ${entrants.size} joined entrants · ${selectedIds.size} selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                    }
                }

                // ------------------------------------------------ draw (US 02.05.01)
                PrimaryButton(
                    when {
                        isDrawing -> "Drawing..."
                        isDrawn -> "Winners Drawn"
                        else -> "Run Automated Winner Draw"
                    },
                    { drawIfReady(current) },
                    Modifier.fillMaxWidth(),
                    enabled = !isDrawn && registrationEnded && !isDrawing
                )
                if (!isDrawn && !registrationEnded) {
                    Text(
                        "The draw runs automatically after registration ends on ${formatDateTime(current.registrationEndDate)}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedText
                    )
                }

                // ------------------------------------------------ broadcast (#43, US 02.10.01)
                if (entrants.isNotEmpty()) {
                    SectionCard("Broadcast Messaging Tool") {
                        AppTextField(
                            value = notificationText,
                            onValueChange = { notificationText = it },
                            label = "Message to selected entrants",
                            placeholder = "Hello waitlist entrants, we will run the draw shortly...",
                            singleLine = false,
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(
                            if (isSending) "Sending..." else "Send Push Notification",
                            {
                                val chosenIds = selectedIds.toList()
                                val errors = lotteryController.validateWaitlistMessage(current, notificationText, chosenIds)
                                if (errors.isNotEmpty()) {
                                    sendStatus = errors.joinToString("\n")
                                } else {
                                    isSending = true
                                    sendStatus = ""
                                    val notification = lotteryController.buildWaitlistNotification(
                                        current, ownerId, chosenIds, notificationText, Date()
                                    )
                                    val recipients = entrants.filter { it.deviceId in selectedIds }
                                    val delivered = recipients.count { it.notificationsEnabled }
                                    // sendNotification calls onSuccess once per save: one for each entrant who allows
                                    // notifications, one for the owner's sent copy, and one for the admin log.
                                    val savesNeeded = delivered + 2
                                    var savesDone = 0
                                    var failed = false
                                    notificationController.sendNotification(
                                        recipients,
                                        ownerId,
                                        notification,
                                        onSuccess = {
                                            savesDone++
                                            if (savesDone == savesNeeded && !failed) {
                                                isSending = false
                                                var status = "Notification sent to $delivered entrant(s)."
                                                val optedOut = recipients.size - delivered
                                                if (optedOut > 0) status += " $optedOut turned notifications off."
                                                sendStatus = status
                                                notificationText = ""
                                                selectedIds = emptySet()
                                            }
                                        },
                                        onFailure = { error ->
                                            if (!failed) {
                                                failed = true
                                                isSending = false
                                                sendStatus = "Could not send the notification: ${error.message}"
                                            }
                                        }
                                    )
                                }
                            },
                            Modifier.fillMaxWidth(),
                            enabled = !isSending
                        )
                        if (sendStatus.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(sendStatus, style = MaterialTheme.typography.bodySmall, color = Charcoal)
                        }
                    }
                }

                // ------------------------------------------------ sent log (US 02.10.02)
                AppCard(Modifier.fillMaxWidth()) {
                    SentNotificationsSection(ownerId, current.id)
                }
            }
        }
    }
}

/** One "ID | Entrant" row of the storyboard's entrant table. */
@Composable
private fun RowScope.EntrantCells(id: String, name: String, highlight: Boolean) {
    Text(
        id,
        style = MaterialTheme.typography.labelSmall,
        color = MutedText,
        maxLines = 1,
        modifier = Modifier.width(110.dp).padding(end = 8.dp)
    )
    Text(
        name,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.weight(1f)
    )
    if (highlight) StatusChip("Winner", SuccessGreenLight, SuccessGreen)
}

@Composable
private fun ColumnScope.EntrantTableRow(id: String, name: String, highlight: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        EntrantCells(id, name, highlight)
    }
}

