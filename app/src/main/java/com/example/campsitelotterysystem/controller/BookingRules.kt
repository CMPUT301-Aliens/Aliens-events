package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * Purpose : Pure booking rules: bookable dates (#30), reservation checks (#31) and who
 *           replaces a winner who declines (#52).
 * Role : Used by WinController and LotteryWinScreen. No Firebase.
 * Outstanding issues : Dates are nights, the same as Filter and ReservationController.bookedDays.
 *                      A stay must be consecutive nights, because Reservation is a check-in/check-out range.
 */
class BookingRules {
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.CANADA)
    private val shortFormat = SimpleDateFormat("MMM d", Locale.CANADA)

    /** Returns [d] moved back to midnight, so dates compare by day. */
    fun dayStart(d: Date): Date = Calendar.getInstance().apply {
        time = d
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.time

    /** Returns the day after [d] (at midnight). */
    fun nextDay(d: Date): Date = Calendar.getInstance().apply {
        time = dayStart(d); add(Calendar.DAY_OF_MONTH, 1)
    }.time

    fun formatDay(d: Date): String = dayFormat.format(d)

    /** Formats a date as "Nov 4". */
    fun formatShort(d: Date): String = shortFormat.format(d)

    /** US 01.04.01 (#30): available dates inside the booking period that are not already booked. */
    fun bookableDates(campsite: Campsite, lottery: Lottery, bookedDates: List<Date>): List<Date> {
        val booked = bookedDates.map { dayStart(it) }.toSet()
        val first = dayStart(lottery.bookingStartDate)
        val last = dayStart(lottery.bookingEndDate)
        return campsite.availableDates.map { dayStart(it) }
            .filter { !it.before(first) && !it.after(last) && it !in booked }
            .distinct().sorted()
    }

    /** True if the dates, once sorted, follow each other one day at a time. */
    fun isConsecutive(dates: List<Date>): Boolean {
        val days = dates.map { dayStart(it) }.distinct().sorted()
        return days.zipWithNext().all { (a, b) -> nextDay(a) == b }
    }

    /** US 01.04.02 (#31): returns the problems with a reservation request, or an empty list. */
    fun validate(
        lottery: Lottery, entrantId: String, campsite: Campsite, chosenDates: List<Date>,
        guests: Int, rulesAccepted: Boolean, bookable: List<Date>
    ): List<String> {
        val errors = mutableListOf<String>()
        if (entrantId !in lottery.winners) errors.add("Only lottery winners can reserve.")
        if (campsite.id !in lottery.campsiteIds) errors.add("This campsite is not part of the lottery.")
        if (chosenDates.isEmpty()) errors.add("Choose at least one date.")
        if (chosenDates.any { dayStart(it) !in bookable }) errors.add("One or more dates are no longer available.")
        if (!isConsecutive(chosenDates)) errors.add("Choose consecutive nights.")
        if (guests <= 0) errors.add("Enter the number of guests.")
        if (guests > campsite.maximumOccupancy) errors.add("This campsite holds at most ${campsite.maximumOccupancy} guests.")
        if (!rulesAccepted) errors.add("Confirm that you have read the rules and guidelines.")
        return errors
    }

    /** US 01.04.03 (#52): a random waiting-list entrant who has not won, or null if nobody is left. */
    fun nextWinner(lottery: Lottery, declinedId: String, random: Random = Random.Default): String? =
        lottery.waitingList.filter { it != declinedId && it !in lottery.winners }
            .distinct().shuffled(random).firstOrNull()
}