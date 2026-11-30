package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.BookingRules
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.WinController
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.Reservation
import java.util.Date

/**
 * Purpose : "Congratulations!" screen for a lottery winner (Figma).
 *           #30 US 01.04.01 shows the dates still available to reserve.
 *           #31 US 01.04.02 lets the winner choose a campsite and dates, and agree to the rules.
 *           #52 US 01.04.03 lets the winner decline, after a confirmation.
 * Role : Loads the lottery's campsites and bookable dates, then calls WinController. Confirm is
 *        disabled outside the booking period (#18). After a reservation, onReserved receives the
 *        saved Reservation, and the caller opens ReservationConfirmationDialog (#53).
 *        Opened from the waitlists menu item with the Lottery the entrant won.
 * Outstanding issues : Dates are chips, not a month calendar, and a stay must be consecutive
 *                      nights. Only the first won lottery opens until the waitlists screen
 *                      (#59/#60) lists them all. The rules checkbox wording belongs to #42.
 */
@Composable
fun LotteryWinScreen(
    lottery: Lottery,
    onBack: () -> Unit = {},
    onReserved: (Reservation) -> Unit = {},
    onDeclined: () -> Unit = {},
    controller: WinController = remember { WinController() },
    campsiteController: CampsiteController = remember { CampsiteController() }
) {
    val context = LocalContext.current
    val userId = remember { getCurrentUserId(context) }
    val rules = remember { BookingRules() }
    val bookingOpen = lottery.isBookingOpen(Date())

    var campsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var selected by remember { mutableStateOf<Campsite?>(null) }
    var bookable by remember { mutableStateOf<List<Date>>(emptyList()) }
    var chosen by remember { mutableStateOf<Set<Date>>(emptySet()) }
    var guests by remember { mutableStateOf("") }
    var rulesAccepted by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showDecline by remember { mutableStateOf(false) }
    var showRules by remember {mutableStateOf(false)}

    LaunchedEffect(lottery.id) {
        lottery.campsiteIds.forEach { id ->
            campsiteController.getCampsite(id,
                onSuccess = { c -> if (c != null) campsites = campsites + c },
                onFailure = { message = "Could not load campsites." })
        }
    }

    fun select(c: Campsite) {
        selected = c
        chosen = emptySet()
        rulesAccepted = false
        controller.loadBookableDates(c, lottery,
            onSuccess = { bookable = it },
            onFailure = { message = "Could not load available dates." })
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Go back") }
            Text("Congratulations!", style = MaterialTheme.typography.headlineSmall)
        }

        if (userId !in lottery.winners) {
            Text("You are not a winner of this lottery.")
            return@Column
        }
        Text("You were selected in the lottery!")

        // #31: choose the campsite
        Text("Select Your Campsite", style = MaterialTheme.typography.titleMedium)
        campsites.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected?.id == c.id, onClick = { select(c) })
                Text("${c.name} (${c.location}, up to ${c.maximumOccupancy} guests, ${c.averageRating}/5)")
            }
        }

        selected?.let { camp ->
            // #30: dates still available. #31: choose which ones.
            Text("Pick Your Dates", style = MaterialTheme.typography.titleMedium)
            Text("Choose consecutive nights.", style = MaterialTheme.typography.bodySmall)
            if (bookable.isEmpty()) Text("No dates are left for this campsite. Choose another or decline.")
            bookable.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d ->
                        val on = d in chosen
                        Box(
                            Modifier.clip(RoundedCornerShape(20.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { chosen = if (on) chosen - d else chosen + d }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(rules.formatShort(d),
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (chosen.isNotEmpty()) {
                Text("Selected: ${chosen.sorted().joinToString(", ") { rules.formatShort(it) }} " +
                        "(total $${camp.pricePerNight * chosen.size})")
            }
            OutlinedTextField(guests, { guests = it.filter(Char::isDigit) },
                label = { Text("Number of guests") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            // #42
            Text("Rules & Guidelines", style = MaterialTheme.typography.titleMedium)
            if (rulesAccepted) Text("You have accepted the rules.")
            OutlinedButton(onClick = {showRules = true}) {
                Text(if (rulesAccepted) "View Rules again" else "Read & accept rules")

            }
        }

        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(
            enabled = selected != null && bookingOpen,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val c = selected ?: return@Button
                controller.reserve(lottery, userId, c, chosen.toList(), guests.toIntOrNull() ?: 0, rulesAccepted,
                    onSuccess = { onReserved(it) },
                    onInvalid = { message = it.joinToString("\n") },
                    onFailure = { message = "Could not save the reservation. Check your connection." })
            }
        ) { Text("Confirm & Reserve Dates") }

        // #52: decline
        if (!bookingOpen) {
            Text("Booking is not open right now.", color = MaterialTheme.colorScheme.error)
        }
        Text("Confirm & Reserve Dates")
    }

    if (showDecline) {
        AlertDialog(
            onDismissRequest = { showDecline = false },
            title = { Text("Decline Reservation?") },
            text = { Text("You will give up your chance to book. Your spot goes to the next entrant.") },
            dismissButton = { TextButton(onClick = { showDecline = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    showDecline = false
                    controller.declineWin(
                        lottery, userId,
                        onSuccess = { onDeclined() },
                        onFailure = { message = "Could not decline. Check your connection." })
                }) { Text("Decline") }
            }
        )
    }

            if (showRules) {
                selected?.let {
                    camp -> RulesConfirmationDialog(
                    campsiteName = camp.name,
                        rules = camp.rulesAndPolicy,
                        onAccept = {
                            rulesAccepted = true
                            showRules = false
                        },
                        onCancel = {showRules = false}
                    )
                }
            }
}