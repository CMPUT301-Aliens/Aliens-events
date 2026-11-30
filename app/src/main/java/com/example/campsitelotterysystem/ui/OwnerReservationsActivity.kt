package com.example.campsitelotterysystem.ui

import androidx.compose.ui.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.ReservationController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreReservationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import com.example.campsitelotterysystem.controller.ReservationLists
import java.util.Calendar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import android.content.Intent




class OwnerReservationsActivity : ComponentActivity(){
    companion object {
        const val EXTRA_CAMPSITE_ID = "campsiteId"
    }
    private var refreshKey by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val campsiteId = intent.getStringExtra(EXTRA_CAMPSITE_ID)
        val ownerId = getCurrentUserId(this)

        setContent {
            CampsiteLotterySystemTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    OwnerReservationsScreen(
                        campsiteId,
                        ownerId,
                        refreshKey,
                        onBack = {finish()},
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
    override fun onResume(){
        super.onResume()
        refreshKey++
    }
}

@Composable
fun OwnerReservationsScreen(campsiteId : String ?, ownerId: String, refreshKey: Int,onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reservationController = remember {ReservationController()}
    val campsiteController = remember {CampsiteController(FirestoreCampsiteDB())}
    val userDB = remember { FirestoreUserDB()}

    var campsite by remember {mutableStateOf<Campsite?>(null)}
    var lists by remember {mutableStateOf(ReservationLists())}
    var guestName by remember {mutableStateOf<Map<String, String>>(emptyMap())}
    var selectedTab by remember {mutableIntStateOf(0)}
    var reservationToReject by remember {mutableStateOf<Reservation?>(null)}
    var isRejecting by remember {mutableStateOf(false)}
    var isLoading by remember {mutableStateOf(true)}
    var message by remember {mutableStateOf("")}
    var reloadCount by remember {mutableIntStateOf(0)}

    LaunchedEffect(refreshKey, reloadCount) {
        if (campsiteId == null) {
            message = "No campsite was given."
            isLoading = false
            return@LaunchedEffect
        }
        campsiteController.getCampsite(
            campsiteId,
            onSuccess = {found -> campsite = found},
            onFailure = {message = "Could not load the campsite"}
        )
        reservationController.getOwnerReservations(
            ownerId , campsiteId,
            onSuccess = {found ->
                lists = found
                isLoading = false
                val ids = (found.active + found.past + found.cancelled).map {it.entrantId}.distinct()
                ids.forEach {id -> userDB.getUserById(
                    id,
                    onSuccess = {user ->
                        val name = user?.name?.ifBlank {null} ?: "Guest"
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

    Column (
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        ScreenHeader("Booking & Availability ", onBack)
        Text(campsite?.name?: "", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading) Text("Loading...")
        if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)

        MonthCalendar(
            bookedDays = reservationController.bookedDays(lists.active + lists.past),
            openDays = campsite?.availableDates?: emptyList()
        )
        if (!isLoading && lists.active.isEmpty() && lists.past.isEmpty()){
            Spacer(modifier = Modifier.height(16.dp))
            Text("No dates are booked for this campsite yet.")
        }
        Spacer(modifier = Modifier.height(16.dp))

        val tabs = listOf(
            "Active (${lists.active.size})",
            "Past (${lists.past.size})",
            "Cancelled (${lists.cancelled.size})",
        )
        TabRow(selectedTabIndex = selectedTab){
            tabs.forEachIndexed {index, title ->
                Tab(selected = selectedTab == index, onClick = {selectedTab = index}, text = {Text(title)})
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        val shown = when (selectedTab) {
            0 -> lists.active
            1 -> lists.past
            else -> lists.cancelled
        }

        if (!isLoading && shown.isEmpty()){
            Text("No reservations here yet.")
        }
        shown.forEach {reservation ->
            ReservationCard(
                reservation = reservation,
                guestName = guestName[reservation.entrantId] ?: "Guest",
                showActions = selectedTab == 0,
                onRejectClick = {reservationToReject = reservation},
                onMessageClick = {
                    val intent = Intent(context, MessageActivity::class.java).apply {
                        putExtra(MessageActivity.EXTRA_RESERVATION_ID, reservation.id)
                        putExtra(MessageActivity.EXTRA_RECIPIENT_ID, reservation.entrantId)
                        putExtra(
                            MessageActivity.EXTRA_HEADER_TITLE,
                            "${guestName[reservation.entrantId] ?: "Guest"} - Guest"
                        )
                    }
                    context.startActivity(intent)
                    }

            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    reservationToReject?.let {target ->
        AlertDialog(
            onDismissRequest = {if (!isRejecting) reservationToReject = null},
            title = {Text("Reject this reservation?")},
            text = {Text("The guest will be refunded and the reservation moves to cancelled") },
            confirmButton = {
                Button(
                    enabled = !isRejecting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        isRejecting = true
                        reservationController.rejectReservation(
                            target,
                            onSuccess = {
                                Toast.makeText(context, "Reservation rejected and refunded",Toast.LENGTH_SHORT).show()
                                    isRejecting = false
                                reservationToReject = null
                                reloadCount++
                            },
                            onInvalid = {problem ->
                                message = problem
                                isRejecting = false
                                reservationToReject = null
                                reloadCount++
                            },
                            onFailure = {error ->
                                message = "Could not reject ${error.message}"
                                isRejecting = false
                                reservationToReject = null
                            }
                        )
                    }
                ) {Text("Reject")}
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !isRejecting,
                    onClick = { reservationToReject = null }) { Text("Cancel") }
            }
        )
    }
}

private val BookedColor = Color(0xFFF39237)
private val OpenColor = Color(0xFFFFF3E0)
private val BlockedColor = Color(0xFFE0E0E0)

fun dayKey(date : Date) : Int {
    val c = Calendar.getInstance().apply {time = date}
    return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
}


@Composable
fun MonthCalendar(bookedDays: List<Date>, openDays: List<Date>) {
    var monthOffset by remember { mutableStateOf(0) }
    val month = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, monthOffset)
    }
    val bookedKeys = bookedDays.map { dayKey(it) }.toSet()
    val openKeys = openDays.map { dayKey(it) }.toSet()
    val year = month.get(Calendar.YEAR)
    val monthNumber = month.get(Calendar.MONTH) + 1
    val firstWeekday = month.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val rows = (firstWeekday + daysInMonth + 6) / 7

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {monthOffset--}) {Text("<")}
            Text(
                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.time),
                modifier = Modifier.weight(1F),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = {monthOffset++}) {Text(">")}
        }
                Row {
                    listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach{
                        Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                    }
                }
            for (row in 0 until rows){
                Row {
                    for (col in 0..6) {
                        val day = row * 7 + col - firstWeekday +1
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day in 1.. daysInMonth) {
                                val key = year * 10000 + monthNumber * 100 + day
                                val color = when (key) {
                                    in bookedKeys -> BookedColor
                                    in openKeys -> OpenColor
                                    else -> BlockedColor
                                }
                                Box(
                                    modifier = Modifier.fillMaxSize().background(color, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("$day", color = if (key in bookedKeys) Color.White else Color.Black)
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
    private fun LegendDot(color : Color, label : String) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(12.dp).background(color, RoundedCornerShape(3.dp)))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }


@Composable
fun ReservationCard(reservation : Reservation, guestName : String, showActions: Boolean, onRejectClick: () -> Unit, onMessageClick: () -> Unit) {

    val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
    val nights = Math.round(
        (reservation.checkOut.time - reservation.checkIn.time) / (24.0 * 60 * 60 * 1000)
    )
    val status = when (reservation.status) {
        "active" -> "Active"
        "past" -> "Completed"
        "cancelled" -> if (reservation.refunded) "Cancelled. Refunded" else "Cancelled"
        "rejected" -> "Rejected . Refunded"
        else -> reservation.status
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = guestName,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${dateFormat.format(reservation.checkIn)} - " +
                        "${dateFormat.format(reservation.checkOut)} . $nights nights",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Guests : ${reservation.numberOfGuests}",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelLarge
            )
            if (showActions) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onMessageClick) {
                        Text("Message Guest")
                    }
                    Button(
                        onClick = onRejectClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Reject")
                    }
                }
            }
        }
    }
}


    @Composable
    fun ScreenHeader(title: String, onBack : () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Go Back")
            }
            Text(title, style = MaterialTheme.typography.headlineSmall)
        }
    }




