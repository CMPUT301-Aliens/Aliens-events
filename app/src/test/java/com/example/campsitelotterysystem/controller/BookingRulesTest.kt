package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import kotlin.random.Random

/**
 * Unit tests for BookingRules: day helpers, bookable dates (#30, US 01.04.01),
 * reservation checks (#31, US 01.04.02) and replacing a winner who declines (#52, US 01.04.03).
 * Dates are built in the phone's time zone with Calendar, the same way BookingRules handles them.
 */
class BookingRulesTest {

    private val rules = BookingRules()

    private val avery = "5f2a9c81d3e04b76"
    private val maya = "3f2b8c1e0a7d4f65"
    private val jordan = "c81e728d9d4c2f63"
    private val sofia = "a87ff679a2f3e71d"

    /** A local date in November 2026 at the given hour. */
    private fun nov(day: Int, hour: Int = 0, minute: Int = 0): Date =
        Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, day, hour, minute, 0)
        }.time

    // Booking period Nov 3 - Nov 8; Avery won.
    private val lottery = Lottery(
        campsiteIds = listOf("campsite-1"),
        numberOfWinners = 1,
        registrationStartDate = nov(1),
        registrationEndDate = nov(2),
        bookingStartDate = nov(3, 9),
        bookingEndDate = nov(8, 17),
        status = "drawn",
        winners = listOf(avery),
        waitingList = listOf(avery, maya, jordan)
    )

    private val campsite = Campsite(
        id = "campsite-1",
        name = "Lake Louise Pine Camp",
        maximumOccupancy = 4,
        availableDates = (1..10).map { nov(it) }
    )

    private val bookable = listOf(nov(4), nov(5), nov(6))

    // ------------------------------------------------------------------ day helpers

    @Test
    fun dayStartMovesToMidnight() {
        assertEquals(nov(4), rules.dayStart(nov(4, 15, 30)))
    }

    @Test
    fun dayStartKeepsMidnightTheSame() {
        assertEquals(nov(4), rules.dayStart(nov(4)))
    }

    @Test
    fun nextDayIsTheFollowingMidnight() {
        assertEquals(nov(5), rules.nextDay(nov(4, 23, 59)))
    }

    @Test
    fun nextDayCrossesTheMonthEnd() {
        val dec1 = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 1) }.time
        assertEquals(dec1, rules.nextDay(nov(30)))
    }

    @Test
    fun formatDayIsYearMonthDay() {
        assertEquals("2026-11-04", rules.formatDay(nov(4, 15)))
    }

    @Test
    fun formatShortShowsMonthAndDay() {
        val text = rules.formatShort(nov(4))
        assertTrue(text, text.startsWith("Nov"))
        assertTrue(text, text.endsWith("4"))
    }

    // ------------------------------------------------------------------ bookable dates (#30)

    @Test
    fun onlyDatesInsideTheBookingPeriodAreBookable() {
        // Booking runs Nov 3 (9 AM) to Nov 8 (5 PM); whole days count, so Nov 3 and Nov 8 are included.
        assertEquals((3..8).map { nov(it) }, rules.bookableDates(campsite, lottery, emptyList()))
    }

    @Test
    fun alreadyBookedDatesAreLeftOut() {
        val result = rules.bookableDates(campsite, lottery, listOf(nov(5), nov(6, 14)))
        assertEquals(listOf(nov(3), nov(4), nov(7), nov(8)), result)
    }

    @Test
    fun datesTheOwnerDidNotOpenAreLeftOut() {
        val partial = campsite.copy(availableDates = listOf(nov(4), nov(7)))
        assertEquals(listOf(nov(4), nov(7)), rules.bookableDates(partial, lottery, emptyList()))
    }

    @Test
    fun bookableDatesAreSortedMidnightsWithoutDuplicates() {
        val messy = campsite.copy(availableDates = listOf(nov(6, 10), nov(4, 8), nov(6, 20), nov(5)))
        assertEquals(listOf(nov(4), nov(5), nov(6)), rules.bookableDates(messy, lottery, emptyList()))
    }

    @Test
    fun noAvailableDatesMeansNothingIsBookable() {
        assertTrue(rules.bookableDates(campsite.copy(availableDates = emptyList()), lottery, emptyList()).isEmpty())
    }

    @Test
    fun everythingBookedMeansNothingIsBookable() {
        val allBooked = (1..10).map { nov(it) }
        assertTrue(rules.bookableDates(campsite, lottery, allBooked).isEmpty())
    }

    // ------------------------------------------------------------------ consecutive nights

    @Test
    fun noDatesCountAsConsecutive() {
        assertTrue(rules.isConsecutive(emptyList()))
    }

    @Test
    fun oneNightIsConsecutive() {
        assertTrue(rules.isConsecutive(listOf(nov(4))))
    }

    @Test
    fun nightsInARowAreConsecutive() {
        assertTrue(rules.isConsecutive(listOf(nov(4), nov(5), nov(6))))
    }

    @Test
    fun orderAndTimeOfDayDoNotMatter() {
        assertTrue(rules.isConsecutive(listOf(nov(6, 18), nov(4, 9), nov(5, 12))))
    }

    @Test
    fun aGapIsNotConsecutive() {
        assertFalse(rules.isConsecutive(listOf(nov(4), nov(6))))
    }

    @Test
    fun theSameNightTwiceCountsOnce() {
        assertTrue(rules.isConsecutive(listOf(nov(4), nov(4, 20), nov(5))))
    }

    // ------------------------------------------------------------------ reservation checks (#31)

    private fun validate(
        entrant: String = avery,
        site: Campsite = campsite,
        dates: List<Date> = listOf(nov(4), nov(5)),
        guests: Int = 2,
        rulesAccepted: Boolean = true,
        open: List<Date> = bookable
    ) = rules.validate(lottery, entrant, site, dates, guests, rulesAccepted, open)

    @Test
    fun validReservationHasNoErrors() {
        assertTrue(validate().isEmpty())
    }

    @Test
    fun guestsAtMaximumOccupancyIsValid() {
        assertTrue(validate(guests = 4).isEmpty())
    }

    @Test
    fun nonWinnerCannotReserve() {
        assertEquals(listOf("Only lottery winners can reserve."), validate(entrant = maya))
    }

    @Test
    fun campsiteOutsideTheLotteryIsAnError() {
        assertEquals(
            listOf("This campsite is not part of the lottery."),
            validate(site = campsite.copy(id = "campsite-9"))
        )
    }

    @Test
    fun noDatesIsAnError() {
        assertEquals(listOf("Choose at least one date."), validate(dates = emptyList()))
    }

    @Test
    fun dateThatIsNoLongerOpenIsAnError() {
        assertEquals(listOf("One or more dates are no longer available."), validate(dates = listOf(nov(6), nov(7))))
    }

    @Test
    fun chosenTimeOfDayDoesNotMatter() {
        assertTrue(validate(dates = listOf(nov(4, 15), nov(5, 9))).isEmpty())
    }

    @Test
    fun nightsWithAGapAreAnError() {
        assertEquals(listOf("Choose consecutive nights."), validate(dates = listOf(nov(4), nov(6))))
    }

    @Test
    fun zeroGuestsIsAnError() {
        assertEquals(listOf("Enter the number of guests."), validate(guests = 0))
    }

    @Test
    fun tooManyGuestsIsAnError() {
        assertEquals(listOf("This campsite holds at most 4 guests."), validate(guests = 5))
    }

    @Test
    fun rulesMustBeAccepted() {
        assertEquals(listOf("Confirm that you have read the rules and guidelines."), validate(rulesAccepted = false))
    }

    @Test
    fun everyProblemIsReportedAtOnce() {
        val errors = validate(entrant = maya, dates = listOf(nov(4), nov(6)), guests = 0, rulesAccepted = false)
        assertEquals(4, errors.size)
        assertTrue("Only lottery winners can reserve." in errors)
        assertTrue("Choose consecutive nights." in errors)
        assertTrue("Enter the number of guests." in errors)
        assertTrue("Confirm that you have read the rules and guidelines." in errors)
    }

    // ------------------------------------------------------------------ replacing a winner who declines (#52)

    @Test
    fun replacementComesFromEntrantsWhoDidNotWin() {
        val replacement = rules.nextWinner(lottery, avery, Random(1))
        assertTrue("picked $replacement", replacement in setOf<String?>(maya, jordan))
    }

    @Test
    fun personWhoDeclinedIsNeverPickedAgain() {
        repeat(50) { seed ->
            assertFalse(rules.nextWinner(lottery, avery, Random(seed)) == avery)
        }
    }

    @Test
    fun otherWinnersAreNotPickedAsReplacement() {
        val twoWinners = lottery.copy(winners = listOf(avery, maya), waitingList = listOf(avery, maya, jordan, sofia))
        repeat(50) { seed ->
            val pick = rules.nextWinner(twoWinners, avery, Random(seed))
            assertTrue("picked $pick", pick in setOf<String?>(jordan, sofia))
        }
    }

    @Test
    fun noReplacementWhenEveryoneAlreadyWon() {
        val everyoneWon = lottery.copy(winners = listOf(avery, maya), waitingList = listOf(avery, maya))
        assertNull(rules.nextWinner(everyoneWon, avery, Random(1)))
    }

    @Test
    fun noReplacementFromAnEmptyWaitlist() {
        assertNull(rules.nextWinner(lottery.copy(waitingList = emptyList()), avery, Random(1)))
    }

    @Test
    fun duplicateWaitlistEntriesDoNotBreakTheReplacement() {
        val dupes = lottery.copy(waitingList = listOf(avery, maya, maya))
        assertEquals(maya, rules.nextWinner(dupes, avery, Random(3)))
    }
}
