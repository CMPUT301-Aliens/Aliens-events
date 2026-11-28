package com.example.campsitelotterysystem.controller


import com.example.campsitelotterysystem.db.FirestoreReservationDB
import com.example.campsitelotterysystem.db.ReservationDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Reservation
import java.util.Calendar
import java.util.Date

/**
 *
 */


data class ReservationLists(
    val active : List<Reservation> = emptyList(),
    val past : List<Reservation> = emptyList(),
    val cancelled : List<Reservation> = emptyList(),
)
class ReservationController (private val reservationDB: ReservationDB = FirestoreReservationDB()){

    fun validateReservation(reservation: Reservation): List<String>{
        val errors = mutableListOf<String>()
        if (!reservation.acceptedRules) errors.add("You must accept the campsite rules.")
        if (!reservation.checkOut.after(reservation.checkIn)) errors.add("Check out must be after Check-In.")
        if (reservation.numberOfGuests < 1) errors.add("At least 1 guest is required.")
        return errors
    }

    fun isDateRangeFree(checkIn: Date, checkOut: Date, existing : List<Reservation>) : Boolean =
        existing.none {
            other ->
            other.status == "active" && checkIn.before(other.checkOut) && other.checkIn.before(checkOut)
        }

    fun splitReservationStatus(reservations : List<Reservation>, now: Date = Date()): ReservationLists{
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
            active.sortedBy {it.checkIn},
            past.sortedByDescending {it.checkIn},
            cancelled.sortedByDescending {it.checkIn}
        )
    }

    fun bookedDays(reservations: List<Reservation>) : List<Date> {
        val days = mutableListOf<Date>()
        for (reservation in reservations) {
            val day = Calendar.getInstance().apply {
                time = reservation.checkIn
                set(Calendar.HOUR_OF_DAY,0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND,0); set(Calendar.MILLISECOND, 0)
            }
            while (day.time.before(reservation.checkOut)) {
                days.add(day.time)
                day.add(Calendar.DAY_OF_MONTH,1)
            }
        }
        return days
    }

    fun getBookedDates(campsiteId: String, onSuccess : (List<Date>) -> Unit, onFailure: (Exception) -> Unit){
        reservationDB.getReservationBookedDates(campsiteId, onSuccess = { onSuccess(bookedDays(it))}, onFailure = onFailure)
        }


    fun rejectReservation(reservation : Reservation, onSuccess :() -> Unit, onInvalid : (String) -> Unit, onFailure : (Exception) -> Unit){
        if (reservation.status != "active") {
            onInvalid("Only active reservations can be rejected.")
            return
        }
        reservationDB.updateReservationStatus(
            reservation.copy(status = "rejected", refunded = true), onSuccess, onFailure
        )
    }

    fun getOwnerReservations(ownerId : String, campsiteId : String? = null, onSuccess : (ReservationLists) -> Unit, onFailure : (Exception) -> Unit ){
        reservationDB.getReservationByOwner(ownerId, onSuccess = {all ->
            val forCampsite = if (campsiteId == null) all else all.filter {it.campsiteId == campsiteId}
            onSuccess(splitReservationStatus(forCampsite))
        },
            onFailure = onFailure)
    }

    fun getEntrantReservations(entrantId : String, onSuccess: (ReservationLists) -> Unit, onFailure: (Exception) -> Unit){
        reservationDB.getReservationByEntrant(entrantId, onSuccess = {onSuccess(splitReservationStatus(it))}, onFailure = onFailure)
    }

    fun getReservation(id : String, onSuccess : (Reservation?) -> Unit, onFailure: (Exception) -> Unit){
        reservationDB.getReservation(id, onSuccess, onFailure)
    }

    fun makeReservation(reservation : Reservation, onSuccess: (String) -> Unit, onInvalid : (List<String>) -> Unit, onFailure : (Exception) -> Unit){
        val errors = validateReservation(reservation)
        if (errors.isNotEmpty()) {
            onInvalid(errors)
            return
        }
        reservationDB.getReservationBookedDates(reservation.campsiteId, onSuccess = {exisitng ->
            if (!isDateRangeFree(reservation.checkIn, reservation.checkOut, exisitng)) {
                onInvalid(listOf("Those dates are already booked."))
            } else {
                reservationDB.addReservation(
                    reservation.copy(status = "active", createdAt = Date()), onSuccess, onFailure)
            }
        }, onFailure = onFailure)
    }

    // TODO cancelReservation -> updateReservationStatus(status = "cancelled" , refunded = true))
    // TODO reservation confirmation through Notification Controller
    // TODO cancellation confirmation through Notification Controller
    // TODO makeReservationCSV(reservation) : String
}