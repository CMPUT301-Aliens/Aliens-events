package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.db.FirestoreReservationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.ReservationDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.model.Reservation
import java.util.Calendar
import java.util.Date
import java.util.UUID

/**
 * Purpose : Validates, calculates cost, confirms campsite reservations, sends confirmation notifications (US 01.05.01),
 * and manages active, past, cancelled, and rejected reservations for entrants and owners.
 * Role : Mediates between the booking/management UI, ReservationDB, and NotificationController.
 * Outstanding issues : CSV export is handled in a separate task.
 */
data class ReservationLists(
    val active: List<Reservation> = emptyList(),
    val past: List<Reservation> = emptyList(),
    val cancelled: List<Reservation> = emptyList()
)

class ReservationController(
    private val reservationDB: ReservationDB = FirestoreReservationDB(),
    private val notificationController: NotificationController = NotificationController(FirestoreNotificationDB()),
    private val userDB: UserDB = FirestoreUserDB()
) {
    fun validateReservation(reservation: Reservation): List<String> {
        val errors = mutableListOf<String>()
        if (!reservation.rulesAccepted && !reservation.acceptedRules) {
            errors.add("You must accept the campsite rules before confirming.")
        }
        if (reservation.reservedDates.isEmpty()) {
            if (!reservation.checkOut.after(reservation.checkIn)) {
                errors.add("Check-out must be after check-in.")
            }
        } else if (reservation.reservedDates.size >= 2 &&
            !reservation.reservedDates.last().after(reservation.reservedDates.first())
        ) {
            errors.add("Check-out must be after check-in.")
        }
        if (reservation.numberOfGuests < 1) {
            errors.add("At least 1 guest is required.")
        }
        return errors
    }

    /**
     * US 01.05.01 (#53): Confirms and saves a reservation, triggers a confirmation notification,
     * and returns the confirmed Reservation containing the Booking ID for the popup.
     */
    fun confirmReservation(
        reservation: Reservation,
        pricePerNight: Double = 0.0,
        onSuccess: (Reservation) -> Unit,
        onInvalid: (List<String>) -> Unit = {},
        onFailure: (Exception) -> Unit
    ) {
        val errors = validateReservation(reservation).toMutableList()
        if (reservation.entrantId.isBlank()) errors.add("Entrant ID is required.")
        if (reservation.campsiteId.isBlank()) errors.add("Campsite ID is required.")
        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }

        val effectiveDates = reservation.reservedDates.ifEmpty {
            listOf(reservation.checkIn, reservation.checkOut)
        }
        val nights = maxOf(1, effectiveDates.size - 1)
        val computedCost = if (reservation.totalCost > 0.0) {
            reservation.totalCost
        } else {
            nights * pricePerNight
        }

        val confirmed = reservation.copy(
            status = "active",
            reservedDates = effectiveDates,
            checkIn = effectiveDates.first(),
            checkOut = effectiveDates.last(),
            rulesAccepted = true,
            acceptedRules = true,
            totalCost = computedCost
        )

        reservationDB.addReservation(
            confirmed,
            onSuccess = { savedId ->
                val finalReservation = confirmed.copy(id = savedId)
                sendReservationConfirmationNotification(finalReservation)
                onSuccess(finalReservation)
            },
            onFailure = onFailure
        )
    }

    fun isDateRangeFree(checkIn: Date, checkOut: Date, existing: List<Reservation>): Boolean =
        existing.none { other ->
            other.status == "active" && checkIn.before(other.checkOut) && other.checkIn.before(checkOut)
        }

    fun splitReservationStatus(reservations: List<Reservation>, now: Date = Date()): ReservationLists {
        val active = mutableListOf<Reservation>()
        val past = mutableListOf<Reservation>()
        val cancelled = mutableListOf<Reservation>()
        for (reservation in reservations) {
            when {
                reservation.status == "cancelled" || reservation.status == "rejected" -> cancelled.add(reservation)
                reservation.status == "past" || !reservation.checkOut.after(now) -> past.add(reservation)
                else -> active.add(reservation)
            }
        }
        return ReservationLists(
            active.sortedBy { it.checkIn },
            past.sortedByDescending { it.checkIn },
            cancelled.sortedByDescending { it.checkIn }
        )
    }

    fun bookedDays(reservations: List<Reservation>): List<Date> {
        val days = mutableListOf<Date>()
        for (reservation in reservations) {
            val day = Calendar.getInstance().apply {
                time = reservation.checkIn
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            while (day.time.before(reservation.checkOut)) {
                days.add(day.time)
                day.add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        return days
    }

    fun getBookedDates(
        campsiteId: String,
        onSuccess: (List<Date>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        reservationDB.getReservationBookedDates(
            campsiteId,
            onSuccess = { onSuccess(bookedDays(it)) },
            onFailure = onFailure
        )
    }

    fun rejectReservation(
        reservation: Reservation,
        onSuccess: () -> Unit,
        onInvalid: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (reservation.status != "active") {
            onInvalid("Only active reservations can be rejected.")
            return
        }
        reservationDB.updateReservationStatus(
            reservation.copy(status = "rejected", refunded = true, refundStatus = "refunded"),
            onSuccess,
            onFailure
        )
    }

    fun getOwnerReservations(
        ownerId: String,
        campsiteId: String? = null,
        onSuccess: (ReservationLists) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        reservationDB.getReservationByOwner(
            ownerId,
            onSuccess = { all ->
                val forCampsite = if (campsiteId == null) all else all.filter { it.campsiteId == campsiteId }
                onSuccess(splitReservationStatus(forCampsite))
            },
            onFailure = onFailure
        )
    }

    fun getEntrantReservations(
        entrantId: String,
        onSuccess: (ReservationLists) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        reservationDB.getReservationByEntrant(
            entrantId,
            onSuccess = { onSuccess(splitReservationStatus(it)) },
            onFailure = onFailure
        )
    }

    fun getReservation(
        id: String,
        onSuccess: (Reservation?) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        reservationDB.getReservation(id, onSuccess, onFailure)
    }

    fun makeReservation(
        reservation: Reservation,
        onSuccess: (String) -> Unit,
        onInvalid: (List<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        val errors = validateReservation(reservation)
        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }
        reservationDB.getReservationBookedDates(
            reservation.campsiteId,
            onSuccess = { existing ->
                if (!isDateRangeFree(reservation.checkIn, reservation.checkOut, existing)) {
                    onInvalid(listOf("Those dates are already booked."))
                } else {
                    val toSave = reservation.copy(
                        status = "active",
                        rulesAccepted = reservation.rulesAccepted || reservation.acceptedRules,
                        acceptedRules = reservation.rulesAccepted || reservation.acceptedRules,
                        reservedDates = reservation.reservedDates.ifEmpty {
                            listOf(reservation.checkIn, reservation.checkOut)
                        },
                        createdAt = Date()
                    )
                    reservationDB.addReservation(
                        toSave,
                        onSuccess = { savedId ->
                            sendReservationConfirmationNotification(toSave.copy(id = savedId))
                            onSuccess(savedId)
                        },
                        onFailure = onFailure
                    )
                }
            },
            onFailure = onFailure
        )
    }


    // US 01.07.01 - Entrant cancels their own reservation.
    fun cancelReservation(
        reservation: Reservation,
        entrantId: String,
        onSuccess: () -> Unit,
        onInvalid: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (entrantId.isBlank() || reservation.entrantId != entrantId) {
            onInvalid("You can only cancel your own reservations.")
            return
        }
        if (reservation.status != "active") {
            onInvalid("Only active reservations can be cancelled.")
            return
        }
        reservationDB.updateReservationStatus(
            reservation.copy(status = "cancelled"),
            onSuccess,
            onFailure
        )
    }

    private fun sendReservationConfirmationNotification(reservation: Reservation) {
        userDB.getUserById(
            reservation.entrantId,
            onSuccess = { entrant ->
                if (entrant != null) {
                    val label = reservation.campsiteName.ifBlank { reservation.campsiteId }
                    val notification = Notification(
                        id = UUID.randomUUID().toString(),
                        timestamp = Date(),
                        senderId = "system",
                        recipientIds = listOf(entrant.deviceId),
                        messageContent = "Reservation confirmed for $label (Booking ID: ${reservation.id}).",
                        type = "reservation_confirmation"
                    )
                    notificationController.sendNotification(
                        recipients = listOf(entrant),
                        senderId = "system",
                        notification = notification,
                        onSuccess = {},
                        onFailure = {}
                    )
                }
            },
            onFailure = {}
        )
    }
}