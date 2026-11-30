
package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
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

    var activeReservations by remember {
        mutableStateOf<List<Reservation>>(emptyList())
    }

    var pastReservations by remember {
        mutableStateOf<List<Reservation>>(emptyList())
    }

    var showingPast by rememberSaveable {
        mutableStateOf(false)
    }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // US 01.07.01 - Cancellation state
    var reservationToCancel by remember {
        mutableStateOf<Reservation?>(null)
    }

    var isCancelling by remember {
        mutableStateOf(false)
    }

    var cancellationError by remember {
        mutableStateOf<String?>(null)
    }

    fun loadReservations() {
        isLoading = true
        errorMessage = null

        controller.getEntrantReservations(
            entrantId = userId,
            onSuccess = { lists ->
                activeReservations = lists.active
                pastReservations = lists.past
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

    val displayedReservations =
        if (showingPast) pastReservations else activeReservations

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Text(
            "My Reservations",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            "View your active and past campsite bookings.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showingPast) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { showingPast = false }
                ) {
                    Text("Active (${activeReservations.size})")
                }

                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { showingPast = true }
                ) {
                    Text("Past (${pastReservations.size})")
                }
            } else {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = { showingPast = false }
                ) {
                    Text("Active (${activeReservations.size})")
                }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { showingPast = true }
                ) {
                    Text("Past (${pastReservations.size})")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            errorMessage != null -> {
                Column {
                    Text(
                        errorMessage!!,
                        color = MaterialTheme.colorScheme.error
                    )

                    TextButton(onClick = { loadReservations() }) {
                        Text("Try again")
                    }
                }
            }

            displayedReservations.isEmpty() -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            if (showingPast) {
                                "No Past Reservations"
                            } else {
                                "No Active Reservations"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            if (showingPast) {
                                "Your completed campsite reservations will appear here."
                            } else {
                                "You don't have any active campsite reservations right now."
                            }
                        )
                    }
                }
            }

            else -> {
                Text(
                    "${displayedReservations.size} ${
                        if (showingPast) "past" else "active"
                    } reservation(s)",
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = displayedReservations,
                        key = { it.id }
                    ) { reservation ->
                        ReservationCard(
                            reservation = reservation,
                            isPast = showingPast,
                            onCancel = {
                                reservationToCancel = reservation
                                cancellationError = null
                            }
                        )
                    }
                }
            }
        }
    }

    // US 01.07.01 - Cancellation confirmation dialog
    reservationToCancel?.let { reservation ->

        AlertDialog(
            onDismissRequest = {
                if (!isCancelling) {
                    reservationToCancel = null
                    cancellationError = null
                }
            },

            title = {
                Text("Cancel Reservation?")
            },

            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Are you sure you want to cancel your reservation at ${
                            reservation.campsiteName.ifBlank {
                                "this campsite"
                            }
                        }?"
                    )

                    Text(
                        "This will mark your reservation as cancelled. " +
                                "It will not automatically issue a refund."
                    )

                    cancellationError?.let { message ->
                        Text(
                            message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },

            confirmButton = {
                Button(
                    enabled = !isCancelling,
                    onClick = {
                        isCancelling = true
                        cancellationError = null

                        controller.cancelReservation(
                            reservation = reservation,
                            entrantId = userId,

                            onSuccess = {
                                isCancelling = false
                                reservationToCancel = null
                                cancellationError = null

                                // Refresh the reservation list.
                                loadReservations()
                            },

                            onInvalid = { message ->
                                isCancelling = false
                                cancellationError = message
                            },

                            onFailure = { error ->
                                isCancelling = false
                                cancellationError =
                                    error.message ?: "Cancellation failed."
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    if (isCancelling) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        Text("Confirm Cancellation")
                    }
                }
            },

            dismissButton = {
                TextButton(
                    enabled = !isCancelling,
                    onClick = {
                        reservationToCancel = null
                        cancellationError = null
                    }
                ) {
                    Text("Keep Reservation")
                }
            }
        )
    }
}

@Composable
private fun ReservationCard(
    reservation: Reservation,
    isPast: Boolean,
    onCancel: () -> Unit
) {
    val dateFormat = remember {
        SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                reservation.campsiteName.ifBlank { "Campsite" },
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                "Location: ${
                    reservation.campsiteLocation.ifBlank {
                        "Not available"
                    }
                }"
            )

            HorizontalDivider()

            Text("Booking ID: ${reservation.id}")
            Text("Check-in: ${dateFormat.format(reservation.checkIn)}")
            Text("Check-out: ${dateFormat.format(reservation.checkOut)}")
            Text("Guests: ${reservation.numberOfGuests}")

            Text(
                "Total Cost: ${
                    String.format(
                        Locale.CANADA,
                        "$%.2f",
                        reservation.totalCost
                    )
                }"
            )

            Text(
                if (isPast) "Status: Past" else "Status: Active",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge
            )

            // Only active reservations can be cancelled.
            if (!isPast && reservation.status == "active") {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Cancel Reservation")
                }
            }
        }
    }
}
