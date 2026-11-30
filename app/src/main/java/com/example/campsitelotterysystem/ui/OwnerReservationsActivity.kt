package com.example.campsitelotterysystem.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.ReservationController
import com.example.campsitelotterysystem.controller.ReservationLists
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Purpose : The owner's "Bookings & Availability" screen (#36 booked dates , #37 active , #38 past , #39 cancelled, #40 rejected ;US 02.06.01 calendar view,
 *           US 02.07.01 - 02.07.03 past / cancelled history, US 02.08.01 reject / cancel,
 *           US 02.12.01 message guest).
 * Role : Opened from the owner dashboard with EXTRA_CAMPSITE_ID. Loads the campsite and its reservations, shows a month calendar (booked / open / blocked),
 *        an "Active | Past | Cancelled" toggle and a card per reservation.Active reservations can be rejected (with a refunded) or the guest can be messaged through MessageActvity.
 * Citations : https://developer.android.com/reference/java/util/Calendar.Builder
 */
class OwnerReservationsActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CAMPSITE_ID = "campsiteId"
    }

    private var refreshKey by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)
        val ownerId = getCurrentUserId(this)

        setContent {
            CampsiteLotterySystemTheme {
                OwnerReservationsScreen(
                    campsiteId,
                    ownerId,
                    refreshKey,
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshKey++
    }
}

@Composable
fun OwnerReservationsScreen(campsiteId: String?, ownerId: String, refreshKey: Int, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reservationController = remember { ReservationController() }
    val campsiteController = remember { CampsiteController(FirestoreCampsiteDB()) }
    val userDB = remember { FirestoreUserDB() }

    var campsite by remember { mutableStateOf<Campsite?>(null) }
    var lists by remember { mutableStateOf(ReservationLists()) }
    var guestName by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var reservationToReject by remember { mutableStateOf<Reservation?>(null) }
    var isRejecting by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var reloadCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey, reloadCount) {
        if (campsiteId == null) {
            message = "No campsite was given."
            isLoading = false
            return@LaunchedEffect
        }
        campsiteController.getCampsite(
            campsiteId,
            onSuccess = { found -> campsite = found },
            onFailure = { message = "Could not load the campsite" }
        )
        reservationController.getOwnerReservations(
            ownerId, campsiteId,
            onSuccess = { found ->
                lists = found
                isLoading = false
                val ids = (found.active + found.past + found.cancelled).map { it.entrantId }.distinct()
                ids.forEach { id ->
                    userDB.getUserById(
                        id,
                        onSuccess = { user ->
                            val name = user?.name?.ifBlank { null } ?: "Guest"
                            guestName = guestName + (id to name)
                        },
                        onFailure = {}
                    )
                }
            },
            onFailure = { error ->
                message = "Could not load reservations : ${error.message}"
                isLoading = false
            }
        )
    }

    AppPage(
        title = "Bookings & Availability",
        subtitle = "View your calendar and manage reservations.",
        onBack = onBack,
        modifier = modifier
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isLoading) LoadingRow()
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)

            AppCard(Modifier.fillMaxWidth()) {
                MonthCalendar(
                    bookedDays = reservationController.bookedDays(lists.active + lists.past),
                    openDays = campsite?.availableDates ?: emptyList(),
                    title = campsite?.name
                )
                if (!isLoading && lists.active.isEmpty() && lists.past.isEmpty()){
                    Text("No dates are booked for this campsite yet.", color = MutedText)
                }
            }

            PillTabs(
                listOf(
                    "Active (${lists.active.size})",
                    "Past (${lists.past.size})",
                    "Cancelled (${lists.cancelled.size})"
                ),
                selectedTab,
                { selectedTab = it }
            )

            val shown = when (selectedTab) {
                0 -> lists.active
                1 -> lists.past
                else -> lists.cancelled
            }

            if (!isLoading && shown.isEmpty()) {
                Text("No reservations here yet.", color = MutedText)
            }
            shown.forEach { reservation ->
                ReservationCard(
                    reservation = reservation,
                    guestName = guestName[reservation.entrantId] ?: "Guest",
                    showActions = selectedTab == 0,
                    onRejectClick = { reservationToReject = reservation },
                    onMessageClick = {
                        val intent = Intent(context, MessageActivity::class.java).apply {
                            putExtra(MessageActivity.EXTRA_RESERVATION_ID, reservation.id)
                            putExtra(MessageActivity.EXTRA_RECIPIENT_ID, reservation.entrantId)
                            putExtra(MessageActivity.EXTRA_HEADER_TITLE, guestName[reservation.entrantId] ?: "Guest")
                        }
                        context.startActivity(intent)
                    }
                )
            }
        }
    }

    reservationToReject?.let { target ->
        ConfirmDangerDialog(
            title = "Reject / Cancel Reservation?",
            text = "The guest will be refunded and the reservation moves to cancelled.",
            confirmLabel = "Reject",
            busy = isRejecting,
            onDismiss = { reservationToReject = null },
            onConfirm = {
                isRejecting = true
                reservationController.rejectReservation(
                    target,
                    onSuccess = {
                        Toast.makeText(context, "Reservation rejected and refunded", Toast.LENGTH_SHORT).show()
                        isRejecting = false
                        reservationToReject = null
                        reloadCount++
                    },
                    onInvalid = { problem ->
                        message = problem
                        isRejecting = false
                        reservationToReject = null
                        reloadCount++
                    },
                    onFailure = { error ->
                        message = "Could not reject ${error.message}"
                        isRejecting = false
                        reservationToReject = null
                    }
                )
            }
        )
    }
}

private val BookedColor = BrandOrange
private val OpenColor = BrandOrangeLight
private val BlockedColor = BlockedGrey

fun dayKey(date: Date): Int {
    val c = Calendar.getInstance().apply { time = date }
    return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}

/**
 * Month grid with booked (orange), open (light orange) and blocked (grey) days.
 * @param title optional campsite name shown at the right of the month row, as in the storyboard
 */
@Composable
fun MonthCalendar(bookedDays: List<Date>, openDays: List<Date>, title: String? = null) {
    var monthOffset by remember { mutableIntStateOf(0) }
    val month = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, monthOffset)
    }
    val bookedKeys = bookedDays.map { dayKey(it) }.toSet()
    val openKeys = openDays.map { dayKey(it) }.toSet()
    val todayKey = dayKey(Date())
    val year = month.get(Calendar.YEAR)
    val monthNumber = month.get(Calendar.MONTH) + 1
    val firstWeekday = month.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (firstWeekday + daysInMonth + 6) / 7

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹",
                style = MaterialTheme.typography.titleLarge,
                color = Charcoal,
                modifier = Modifier.clip(CircleShape).clickable { monthOffset-- }.padding(horizontal = 10.dp)
            )
            Text(
                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.time),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                "›",
                style = MaterialTheme.typography.titleLarge,
                color = Charcoal,
                modifier = Modifier.clip(CircleShape).clickable { monthOffset++ }.padding(horizontal = 10.dp)
            )
            Spacer(Modifier.weight(1f))
            if (!title.isNullOrBlank()) {
                Text(title, style = MaterialTheme.typography.labelSmall, color = BrandOrangeDark, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach {
                Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = MutedText)
            }
        }
        for (row in 0 until rows) {
            Row {
                for (col in 0..6) {
                    val day = row * 7 + col - firstWeekday + 1
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f).padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day in 1..daysInMonth) {
                            val key = year * 10000 + monthNumber * 100 + day
                            val color = when (key) {
                                in bookedKeys -> BookedColor
                                in openKeys -> OpenColor
                                else -> BlockedColor
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(color, RoundedCornerShape(6.dp))
                                    .then(
                                        if (key == todayKey) Modifier.border(1.5.dp, BrandOrangeDark, RoundedCornerShape(6.dp))
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$day",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (key in bookedKeys) Color.White else Charcoal
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(BookedColor, "Booked")
            LegendDot(OpenColor, "Open")
            LegendDot(BlockedColor, "Blocked")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedText)
    }
}

@Composable
fun ReservationCard(reservation: Reservation, guestName: String, showActions: Boolean, onRejectClick: () -> Unit, onMessageClick: () -> Unit) {
    val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    val nights = Math.round(
        (reservation.checkOut.time - reservation.checkIn.time) / (24.0 * 60 * 60 * 1000)
    )
    val (status, chipBg, chipFg) = when (reservation.status) {
        "active" -> Triple("Active", SuccessGreenLight, SuccessGreen)
        "past" -> Triple("Completed", SuccessGreenLight, SuccessGreen)
        "cancelled" -> Triple(if (reservation.refunded) "Cancelled · Refunded" else "Cancelled", DangerRedLight, DangerRed)
        "rejected" -> Triple("Rejected · Refunded", DangerRedLight, DangerRed)
        else -> Triple(reservation.status, BrandOrangeLight, BrandOrangeDark)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(guestName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            StatusChip(status, chipBg, chipFg)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "${dateFormat.format(reservation.checkIn)} – ${dateFormat.format(reservation.checkOut)} · $nights night${if (nights == 1L) "" else "s"}",
            style = MaterialTheme.typography.bodySmall,
            color = MutedText
        )
        Text("Guests: ${reservation.numberOfGuests}", style = MaterialTheme.typography.bodySmall, color = MutedText)
        if (showActions) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlineOrangeButton("Message Guest", onMessageClick, Modifier.weight(1f))
                DangerOutlineButton("Reject / Cancel Reservation", onRejectClick, Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Cancellation requires confirmation and refund review.",
                style = MaterialTheme.typography.labelSmall,
                color = MutedText
            )
        }
    }
}

/**
 * Small orange title bar with a back button, for screens that still call it (for example the QR code
 * screen). New screens use AppHeader / AppPage instead, which draw the full-width orange header.
 */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(BrandOrange)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go Back", tint = Color.White)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}
