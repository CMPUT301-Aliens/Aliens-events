package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.ReservationController
import com.example.campsitelotterysystem.model.Reservation
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ActiveReservationsScreen(
    userId: String,
    onBack: () -> Unit
) {
    val controller = remember { ReservationController() }

    var reservations by remember {
        mutableStateOf<List<Reservation>>(emptyList())
    }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadReservations() {
        isLoading = true
        errorMessage = null

        controller.getEntrantReservations(
            entrantId = userId,

            onSuccess = { reservationLists ->
                reservations = reservationLists.active
                isLoading = false
            },

            onFailure = { error ->
                errorMessage =
                    error.message ?: "Unable to load reservations."
                isLoading = false
            }
        )
    }

    LaunchedEffect(userId) {
        loadReservations()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text("Back")
            }
        }

        Text(
            text = "My Active Reservations",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "View your upcoming and ongoing campsite bookings.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(20.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            errorMessage != null -> {
                Column {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error
                    )

                    TextButton(onClick = { loadReservations() }) {
                        Text("Try again")
                    }
                }
            }

            reservations.isEmpty() -> {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = "No Active Reservations",
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "You don't have any active campsite reservations right now."
                        )
                    }
                }
            }

            else -> {
                Text(
                    text = "${reservations.size} active reservation(s)",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = reservations,
                        key = { reservation ->
                            reservation.id
                        }
                    ) { reservation ->

                        ReservationCard(reservation)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReservationCard(
    reservation: Reservation
) {
    val dateFormat = remember {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    }

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = reservation.campsiteName.ifBlank {
                    "Campsite"
                },
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "Location: ${reservation.campsiteLocation.ifBlank { "Not available" }}"
            )

            HorizontalDivider()

            Text(
                text = "Booking ID: ${reservation.id}"
            )

            Text(
                text = "Check-in: ${dateFormat.format(reservation.checkIn)}"
            )

            Text(
                text = "Check-out: ${dateFormat.format(reservation.checkOut)}"
            )

            Text(
                text = "Guests: ${reservation.numberOfGuests}"
            )

            Text(
                text = "Total Cost: ${
                    String.format(
                        Locale.CANADA,
                        "$%.2f",
                        reservation.totalCost
                    )
                }"
            )

            Text(
                text = "Status: Active",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}