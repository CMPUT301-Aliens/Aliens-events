package com.example.campsitelotterysystem.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.ReservationController
import com.example.campsitelotterysystem.controller.ReservationLists
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Purpose : Entrant "My Bookings" screen (US 01.06.01 active bookings, US 01.06.02 past bookings,
 *           US 01.07.01 cancel a reservation, US 01.07.02 cancellation confirmation).
 * Authors : Original screen, Active/Past tabs and the cancel flow by Mudit (PRs #138, #139, #146).
 *           Restyled to the storyboard, Cancelled tab, card buttons and the #58 cancellation
 *           notification + CSV (CancellationConfirmationDialog) added by Edward, with help from
 *           AI - Claude - 2026-11-30.
 * Role : Loads the entrant's reservations through ReservationController.getEntrantReservations and
 *        cancels through ReservationController.cancelReservation. Each card can open the booking ticket
 *        (ReservationConfirmationDialog), message the owner (MessageActivity), or reopen the campsite
 *        to leave a rating / book again (onOpenCampsite). After cancelling, CancellationConfirmationDialog
 *        confirms it and offers a CSV download; the controller also sends a notification.
 *        MyBookingsScreen is the full screen; ActiveReservationsScreen (the original name) still works.
 * Outstanding issues : Cancelling does not issue a refund automatically (as US 01.07.01 was scoped).
 */
@Composable
fun MyBookingsScreen(
    userId: String,
    onOpenSearch: () -> Unit = {},
    onOpenWaitlists: (() -> Unit)? = null,
    onOpenProfile: (() -> Unit)? = null,
    onOpenCampsite: (Campsite) -> Unit = {},
    onOpenNotifications: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val controller = remember { ReservationController() }
    val campsiteController = remember { CampsiteController() }

    var lists by remember { mutableStateOf(ReservationLists()) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var reservationToCancel by remember { mutableStateOf<Reservation?>(null) }
    var isCancelling by remember { mutableStateOf(false) }
    var cancellationError by remember { mutableStateOf<String?>(null) }
    var ticketToShow by remember { mutableStateOf<Reservation?>(null) }
    var justCancelled by remember { mutableStateOf<Reservation?>(null) } // US 01.07.02 confirmation

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    fun toast(text: String) { scope.launch { snackbarHostState.showSnackbar(text) } }
    fun closeMenu(then: () -> Unit = {}) {
        scope.launch { drawerState.close() }
        then()
    }
    BackHandler(enabled = drawerState.isOpen) { closeMenu() }

    fun loadReservations() {
        isLoading = true
        errorMessage = null
        controller.getEntrantReservations(
            entrantId = userId,
            onSuccess = { found ->
                lists = found
                isLoading = false
            },
            onFailure = { error ->
                errorMessage = error.message ?: "Unable to load reservations."
                isLoading = false
            }
        )
    }

    LaunchedEffect(userId) { loadReservations() }

    /** Looks up the campsite so the caller can open its details (Leave a Rating / Book Again). */
    fun openCampsite(reservation: Reservation) {
        campsiteController.getCampsite(
            reservation.campsiteId,
            onSuccess = { found -> if (found != null) onOpenCampsite(found) else toast("This campsite is no longer listed.") },
            onFailure = { toast("Could not open the campsite.") }
        )
    }

    /** Finds the campsite's owner, then opens the chat for this booking. */
    fun messageOwner(reservation: Reservation) {
        campsiteController.getCampsite(
            reservation.campsiteId,
            onSuccess = { found ->
                if (found == null || found.ownerId.isBlank()) {
                    toast("Could not find the campsite owner.")
                } else {
                    context.startActivity(
                        Intent(context, MessageActivity::class.java).apply {
                            putExtra(MessageActivity.EXTRA_RESERVATION_ID, reservation.id)
                            putExtra(MessageActivity.EXTRA_RECIPIENT_ID, found.ownerId)
                            putExtra(MessageActivity.EXTRA_CURRENT_USER_ID, userId)
                            putExtra(MessageActivity.EXTRA_HEADER_TITLE, reservation.campsiteName.ifBlank { "Campsite Owner" })
                        }
                    )
                }
            },
            onFailure = { toast("Could not find the campsite owner.") }
        )
    }

    val tabs = listOf(
        "Active (${lists.active.size})",
        "Past (${lists.past.size})",
        "Cancelled (${lists.cancelled.size})"
    )
    val shown = when (selectedTab) {
        0 -> lists.active
        1 -> lists.past
        else -> lists.cancelled
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                subtitle = "Quick access to core screens",
                items = buildList {
                    add(DrawerItem("Explore / Search", { closeMenu(onOpenSearch) }))
                    if (onOpenWaitlists != null) add(DrawerItem("Waitlists", { closeMenu(onOpenWaitlists) }))
                    add(DrawerItem("Bookings", { closeMenu() }, selected = true))
                    if (onOpenNotifications != null) add(DrawerItem("Notifications", { closeMenu(onOpenNotifications) }))
                    if (onOpenProfile != null) add(DrawerItem("Profile", { closeMenu(onOpenProfile) }))
                }
            )
        }
    ) {
        Box(Modifier.fillMaxSize()) {
            AppPage(
                title = "My Bookings",
                subtitle = "Track your current and upcoming stays",
                onMenu = { scope.launch { drawerState.open() } }
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { PillTabs(tabs, selectedTab, { selectedTab = it }) }

                    when {
                        isLoading -> item { LoadingRow() }

                        errorMessage != null -> item {
                            AppCard(Modifier.fillMaxWidth()) {
                                Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.height(8.dp))
                                OutlineOrangeButton("Try again", { loadReservations() })
                            }
                        }

                        shown.isEmpty() -> item {
                            AppCard(Modifier.fillMaxWidth(), contentPadding = 20.dp) {
                                Text(
                                    when (selectedTab) {
                                        0 -> "No Active Reservations"
                                        1 -> "No Past Reservations"
                                        else -> "No Cancelled Reservations"
                                    },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    when (selectedTab) {
                                        0 -> "You don't have any active campsite reservations right now."
                                        1 -> "Your completed campsite reservations will appear here."
                                        else -> "Reservations you cancel, or that an owner cancels, will appear here."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedText
                                )
                                if (selectedTab == 0) {
                                    Spacer(Modifier.height(10.dp))
                                    PrimaryButton("Explore campsites", onOpenSearch, Modifier.fillMaxWidth())
                                }
                            }
                        }

                        else -> items(shown, key = { it.id }) { reservation ->
                            BookingCard(
                                reservation = reservation,
                                onViewTicket = { ticketToShow = reservation },
                                onMessageOwner = { messageOwner(reservation) },
                                onCancel = {
                                    reservationToCancel = reservation
                                    cancellationError = null
                                },
                                onOpenCampsite = { openCampsite(reservation) }
                            )
                        }
                    }
                    item { Spacer(Modifier.navigationBarsPadding()) }
                }
            }
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }

    // US 01.07.01 - Cancellation confirmation
    reservationToCancel?.let { reservation ->
        AlertDialog(
            onDismissRequest = {
                if (!isCancelling) {
                    reservationToCancel = null
                    cancellationError = null
                }
            },
            containerColor = CardSurface,
            title = { Text("Cancel Reservation?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Your upcoming stay at ${reservation.campsiteName.ifBlank { "this campsite" }} will be cancelled " +
                                "and the campsite released for other entrants.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText
                    )
                    Text(
                        "This does not issue a refund automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedText
                    )
                    cancellationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                DangerButton(
                    if (isCancelling) "Cancelling..." else "Confirm Cancellation",
                    {
                        isCancelling = true
                        cancellationError = null
                        controller.cancelReservation(
                            reservation = reservation,
                            entrantId = userId,
                            onSuccess = {
                                isCancelling = false
                                reservationToCancel = null
                                justCancelled = reservation.copy(status = "cancelled")
                                loadReservations()
                            },
                            onInvalid = { message ->
                                isCancelling = false
                                cancellationError = message
                            },
                            onFailure = { error ->
                                isCancelling = false
                                cancellationError = error.message ?: "Cancellation failed."
                            }
                        )
                    },
                    enabled = !isCancelling
                )
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !isCancelling,
                    onClick = { reservationToCancel = null; cancellationError = null }
                ) { Text("Keep Reservation", color = Charcoal) }
            }
        )
    }

    justCancelled?.let { reservation ->
        CancellationConfirmationDialog(reservation = reservation, controller = controller, onDone = { justCancelled = null })
    }

    ticketToShow?.let { reservation ->
        ReservationConfirmationDialog(reservation = reservation, onDone = { ticketToShow = null })
    }
}

/** The original entry point from Mudit's screen; opens the same bookings screen. */
@Composable
fun ActiveReservationsScreen(userId: String, onBack: () -> Unit) {
    MyBookingsScreen(userId = userId, onOpenSearch = onBack)
}

/**
 * One booking, as in the storyboard: name, location, a status chip, booking ID, dates, guests, cost,
 * and the buttons for that status.
 */
@Composable
private fun BookingCard(
    reservation: Reservation,
    onViewTicket: () -> Unit,
    onMessageOwner: () -> Unit,
    onCancel: () -> Unit,
    onOpenCampsite: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val nights = reservation.reservedDates.sorted()
    // Use the nights the entrant picked when we have them, so this matches the booking ticket.
    val datesText = if (nights.isNotEmpty()) {
        val first = dateFormat.format(nights.first())
        val last = dateFormat.format(nights.last())
        (if (first == last) first else "$first – $last") + " · ${nights.size} night${if (nights.size == 1) "" else "s"}"
    } else {
        "${dateFormat.format(reservation.checkIn)} – ${dateFormat.format(reservation.checkOut)}"
    }
    val (statusLabel, chipBg, chipFg) = when (reservation.status) {
        "active" -> Triple("Confirmed", SuccessGreenLight, SuccessGreen)
        "past" -> Triple("Completed", SuccessGreenLight, SuccessGreen)
        "rejected" -> Triple("Cancelled by Owner" + if (reservation.refunded) " · Refunded" else "", DangerRedLight, DangerRed)
        "cancelled" -> Triple("Cancelled" + if (reservation.refunded) " · Refunded" else "", DangerRedLight, DangerRed)
        else -> Triple(reservation.status.replaceFirstChar { it.uppercase() }, BrandOrangeLight, BrandOrangeDark)
    }
    val isActive = reservation.status == "active" && !reservation.checkOut.before(java.util.Date())
    val isCancelled = reservation.status == "cancelled" || reservation.status == "rejected"

    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                reservation.campsiteName.ifBlank { "Campsite" },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            StatusChip(statusLabel, chipBg, chipFg)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${reservation.campsiteLocation.ifBlank { "Location not available" }} · Up to ${reservation.numberOfGuests} guests",
            style = MaterialTheme.typography.labelMedium,
            color = BrandOrangeDark
        )
        Text("Booking Reference ID: ${reservation.id}", style = MaterialTheme.typography.labelSmall, color = MutedText)
        Spacer(Modifier.height(8.dp))
        InfoRow("Reserved dates", datesText)
        InfoRow("Occupancy booked", "${reservation.numberOfGuests} guests")
        InfoRow("Total cost", String.format(Locale.CANADA, "$%.2f", reservation.totalCost))
        Spacer(Modifier.height(10.dp))

        when {
            isActive -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SuccessButton("View Booking Ticket", onViewTicket, Modifier.weight(1f))
                    OutlineOrangeButton("Message Owner", onMessageOwner, Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                DangerButton("Cancel Reservation", onCancel, Modifier.fillMaxWidth())
            }
            isCancelled -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlineOrangeButton("Message Owner", onMessageOwner, Modifier.weight(1f))
                    OutlineOrangeButton("Book Again", onOpenCampsite, Modifier.weight(1f))
                }
            }
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SuccessButton("Leave a Rating", onOpenCampsite, Modifier.weight(1f))
                    OutlineOrangeButton("Book Again", onOpenCampsite, Modifier.weight(1f))
                }
            }
        }
    }
}
