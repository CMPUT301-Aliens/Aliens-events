package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.BookingRules
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.WinController
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Purpose : "Congratulations!" screen for a lottery winner (Figma; US 01.04.01 - 01.04.03, 02.11.01).
 *           #30 US 01.04.01 shows the dates still available to reserve, on a month calendar.
 *           #31 US 01.04.02 lets the winner choose a campsite and dates, and agree to the rules.
 *           #52 US 01.04.03 lets the winner decline, after a confirmation.
 * Role : Loads the lottery's campsites and bookable dates, then calls WinController. Confirm is
 *        disabled outside the booking period (#18). After a reservation, onReserved receives the
 *        saved Reservation, and the caller opens ReservationConfirmationDialog (#53).
 *        Opened from the waitlists menu item with the Lottery the entrant won.
 * Outstanding issues : A stay must be consecutive nights. Only the first won lottery opens until the
 *                      waitlists screen (#59/#60) lists them all.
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
    var showRules by remember { mutableStateOf(false) }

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

    val isWinner = userId in lottery.winners

    AppPage(
        title = if (isWinner) "Congratulations!" else "Lottery Result",
        subtitle = if (isWinner) "You were selected in the lottery!" else null,
        onBack = onBack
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
            if (!isWinner) {
                Text("You are not a winner of this lottery.", color = MutedText)
                return@Column
            }

            // #31: choose the campsite
            SectionCard("Select Your Campsite") {
                if (campsites.isEmpty()) LoadingRow()
                campsites.forEach { c ->
                    val on = selected?.id == c.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (on) BrandOrangeLight else FieldSurface)
                            .border(1.dp, if (on) BrandOrange else CardBorder, RoundedCornerShape(8.dp))
                            .clickable { select(c) }
                            .padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = on, onClick = { select(c) },
                            colors = RadioButtonDefaults.colors(selectedColor = BrandOrange)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.labelLarge)
                            Text("${c.location} · Up to ${c.maximumOccupancy} guests",
                                style = MaterialTheme.typography.labelSmall, color = MutedText)
                        }
                        Text("★ ${String.format(Locale.getDefault(), "%.1f", c.averageRating)}",
                            style = MaterialTheme.typography.labelMedium, color = BrandOrangeDark)
                    }
                }
            }

            selected?.let { camp ->
                // #30: dates still available. #31: choose which ones.
                SectionCard("Pick Your Dates") {
                    Text("Choose consecutive nights.", style = MaterialTheme.typography.labelSmall, color = MutedText)
                    Spacer(Modifier.height(6.dp))
                    if (bookable.isEmpty()) {
                        Text("No dates are left for this campsite. Choose another or decline.", color = MutedText,
                            style = MaterialTheme.typography.bodySmall)
                    } else {
                        SelectableMonthCalendar(
                            bookable = bookable,
                            chosen = chosen,
                            onToggle = { d -> chosen = if (d in chosen) chosen - d else chosen + d }
                        )
                    }
                    if (chosen.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(FieldSurface).padding(10.dp)) {
                            Text("Selected dates", style = MaterialTheme.typography.labelSmall, color = MutedText, modifier = Modifier.weight(1f))
                            Text(
                                "${chosen.sorted().joinToString(", ") { rules.formatShort(it) }} · $${camp.pricePerNight * chosen.size}",
                                style = MaterialTheme.typography.labelMedium, color = BrandOrangeDark, textAlign = TextAlign.End
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AppTextField(guests, { guests = it.filter(Char::isDigit) }, "Number of guests", Modifier.fillMaxWidth(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                }

                // #42
                SectionCard("Rules & Guidelines") {
                    Row(
                        Modifier.fillMaxWidth().clickable { showRules = true },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rulesAccepted,
                            onCheckedChange = { showRules = true },
                            colors = CheckboxDefaults.colors(checkedColor = SuccessGreen)
                        )
                        Text(
                            "I have read and agree to the rules and guidelines",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    TextButton(onClick = { showRules = true }) {
                        Text(if (rulesAccepted) "View rules again" else "Read the rules", color = BrandOrangeDark)
                    }
                }
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (!bookingOpen) {
                Text("Booking is not open right now.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            SuccessButton(
                "Confirm & Reserve Dates",
                {
                    val c = selected ?: return@SuccessButton
                    controller.reserve(lottery, userId, c, chosen.toList(), guests.toIntOrNull() ?: 0, rulesAccepted,
                        onSuccess = { onReserved(it) },
                        onInvalid = { message = it.joinToString("\n") },
                        onFailure = { message = "Could not save the reservation. Check your connection." })
                },
                Modifier.fillMaxWidth(),
                enabled = selected != null && bookingOpen
            )

            // #52: decline
            DangerButton("Decline Reservation", { showDecline = true }, Modifier.fillMaxWidth())
            Text(
                "If you decline the reservation, your spot will be given to the next entrant.",
                style = MaterialTheme.typography.labelSmall,
                color = MutedText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDecline) {
        ConfirmDangerDialog(
            title = "Decline Reservation?",
            text = "You will give up your chance to book. Your spot goes to the next entrant.",
            confirmLabel = "Decline",
            onDismiss = { showDecline = false },
            onConfirm = {
                showDecline = false
                controller.declineWin(
                    lottery, userId,
                    onSuccess = { onDeclined() },
                    onFailure = { message = "Could not decline. Check your connection." })
            }
        )
    }

    if (showRules) {
        selected?.let { camp ->
            RulesConfirmationDialog(
                campsiteName = camp.name,
                rules = camp.rulesAndPolicy,
                onAccept = {
                    rulesAccepted = true
                    showRules = false
                },
                onCancel = { showRules = false }
            )
        }
    }
}

/**
 * Month calendar where only the bookable days can be tapped (light orange); chosen days are orange.
 * Starts on the month of the first bookable day.
 */
@Composable
private fun SelectableMonthCalendar(bookable: List<Date>, chosen: Set<Date>, onToggle: (Date) -> Unit) {
    val bookableByKey = remember(bookable) { bookable.associateBy { dayKey(it) } }
    val chosenKeys = chosen.map { dayKey(it) }.toSet()
    val first = remember(bookable) { bookable.minOrNull() ?: Date() }
    var monthOffset by remember(bookable) { mutableIntStateOf(0) }

    val month = Calendar.getInstance().apply {
        time = first
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, monthOffset)
    }
    val year = month.get(Calendar.YEAR)
    val monthNumber = month.get(Calendar.MONTH) + 1
    val firstWeekday = month.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (firstWeekday + daysInMonth + 6) / 7

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.clip(CircleShape).clickable { monthOffset-- }.padding(horizontal = 10.dp))
            Text(SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.time),
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("›", style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.clip(CircleShape).clickable { monthOffset++ }.padding(horizontal = 10.dp))
        }
        Row {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MutedText)
            }
        }
        for (row in 0 until rows) {
            Row {
                for (col in 0..6) {
                    val day = row * 7 + col - firstWeekday + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (day in 1..daysInMonth) {
                            val key = year * 10000 + monthNumber * 100 + day
                            val date = bookableByKey[key]
                            val isChosen = key in chosenKeys
                            val bg = when {
                                isChosen -> BrandOrange
                                date != null -> BrandOrangeLight
                                else -> Color.Transparent
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(bg)
                                    .then(if (date != null) Modifier.clickable { onToggle(chosen.firstOrNull { dayKey(it) == key } ?: date) } else Modifier),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$day",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isChosen -> Color.White
                                        date != null -> Charcoal
                                        else -> CardBorder
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CalendarLegend(BrandOrangeLight, "Available")
            CalendarLegend(BrandOrange, "Selected")
            CalendarLegend(CardBorder, "Unavailable")
        }
    }
}

@Composable
private fun CalendarLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedText)
    }
}
