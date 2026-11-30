package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.FirestoreWinnerDB
import com.example.campsitelotterysystem.db.WinnerDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import java.util.Date

/**
 * Purpose : A lottery winner's booking: bookable dates (#30), reserving a campsite and dates (#31)
 *           and declining a win (#52).
 * Role : Applies BookingRules, then saves through ReservationController.confirmReservation (#53),
 *        so the confirmation notification and the shared Reservation come from there.
 * Design pattern : Dependency injection, so tests can pass fakes.
 * Outstanding issues : Reserve is not atomic: two winners booking the same date at the same moment
 *                      could both succeed. The replacement winner is saved but not notified (#59).
 */
class WinController(
    private val reservationController: ReservationController = ReservationController(),
    private val winnerDB: WinnerDB = FirestoreWinnerDB(),
    private val rules: BookingRules = BookingRules(),
    private val lotteryController: LotteryController = LotteryController(FirestoreLotteryDB(), FirestoreUserDB())
) {
    /** US 01.04.01 (#30): the dates the winner can still reserve for [campsite]. */
    fun loadBookableDates(
        campsite: Campsite, lottery: Lottery,
        onSuccess: (List<Date>) -> Unit, onFailure: (Exception) -> Unit
    ) {
        reservationController.getBookedDates(campsite.id,
            onSuccess = { booked -> onSuccess(rules.bookableDates(campsite, lottery, booked)) },
            onFailure = onFailure)
    }

    /** US 01.04.02 (#31): checks the request, then saves it with confirmReservation. */
    fun reserve(
        lottery: Lottery, entrantId: String, campsite: Campsite, dates: List<Date>,
        guests: Int, rulesAccepted: Boolean,
        onSuccess: (Reservation) -> Unit, onInvalid: (List<String>) -> Unit, onFailure: (Exception) -> Unit
    ) {
        val bookingProblems = lotteryController.validateBookingConfirmation(lottery, entrantId, Date())
        if (bookingProblems.isNotEmpty()) {
            onInvalid(bookingProblems)
            return
        }
        reservationController.getEntrantReservations(entrantId, onSuccess = { lists ->
            reservationController.getBookedDates(campsite.id, onSuccess = { booked ->
                val bookable = rules.bookableDates(campsite, lottery, booked)
                val errors = rules.validate(lottery, entrantId, campsite, dates, guests, rulesAccepted, bookable)
                    .toMutableList()
                if (lists.active.any { it.lotteryId == lottery.id }) {
                    errors.add("You have already reserved for this lottery.")
                }
                if (errors.isNotEmpty()) {
                    onInvalid(errors)
                    return@getBookedDates
                }
                val nights = dates.map { rules.dayStart(it) }.distinct().sorted()
                val checkIn = nights.first()
                val checkOut = rules.nextDay(nights.last())
                val reservation = Reservation(
                    entrantId = entrantId, ownerId = campsite.ownerId,
                    campsiteId = campsite.id, lotteryId = lottery.id,
                    campsiteName = campsite.name, campsiteLocation = campsite.location,
                    checkIn = checkIn, checkOut = checkOut,
                    reservedDates = listOf(checkIn, checkOut),
                    numberOfGuests = guests,
                    totalCost = campsite.pricePerNight * nights.size,
                    rulesAccepted = true, acceptedRules = true
                )
                reservationController.confirmReservation(
                    reservation, campsite.pricePerNight, onSuccess, onInvalid, onFailure)
            }, onFailure = onFailure)
        }, onFailure = onFailure)
    }

    /**
     * US 01.04.03 (#52): the winner declines. They leave the winners and waiting list and the next
     * entrant becomes a winner. Sends back the new winner's ID, or null if nobody was left.
     */
    fun declineWin(
        lottery: Lottery, entrantId: String,
        onSuccess: (String?) -> Unit, onFailure: (Exception) -> Unit
    ) {
        val replacement = rules.nextWinner(lottery, entrantId)
        winnerDB.removeWinner(lottery.id, entrantId, onSuccess = {
            if (replacement == null) onSuccess(null)
            else winnerDB.addWinner(lottery.id, replacement,
                onSuccess = { onSuccess(replacement) }, onFailure = onFailure)
        }, onFailure = onFailure)
    }
}