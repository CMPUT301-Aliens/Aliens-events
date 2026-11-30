package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Filter
import com.example.campsitelotterysystem.model.Lottery
import java.util.Calendar
import java.util.Date
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unit tests for booking rules (#30, #31, #52) and the match score, with no Firebase. */
class BookingRulesTest {
    private val rules = BookingRules()
    private val matcher = MatchScoreCalculator()

    private fun day(m: Int, d: Int): Date =
        Calendar.getInstance().apply { set(2026, m - 1, d, 12, 0, 0) }.time

    private val camp = Campsite(id = "c1", name = "Test Camp", location = "Banff, AB", maximumOccupancy = 4,
        pricePerNight = 50.0, availableDates = listOf(day(12, 1), day(12, 2), day(12, 20)))
    private val lottery = Lottery(id = "l1", campsiteIds = listOf("c1"), winners = listOf("w1"),
        waitingList = listOf("w1", "a", "b"), bookingStartDate = day(12, 1), bookingEndDate = day(12, 10))

    private fun bookable() = rules.bookableDates(camp, lottery, emptyList())

    @Test fun bookable_isInsideBookingPeriod() = assertEquals(2, bookable().size)

    @Test fun bookable_leavesOutBookedDates() =
        assertEquals(1, rules.bookableDates(camp, lottery, listOf(day(12, 1))).size)

    @Test fun validate_goodRequestHasNoErrors() =
        assertTrue(rules.validate(lottery, "w1", camp, listOf(day(12, 1)), 2, true, bookable()).isEmpty())

    @Test fun validate_nonWinnerIsRejected() =
        assertTrue(rules.validate(lottery, "x", camp, listOf(day(12, 1)), 2, true, bookable()).isNotEmpty())

    @Test fun validate_tooManyGuestsIsRejected() =
        assertEquals(1, rules.validate(lottery, "w1", camp, listOf(day(12, 1)), 9, true, bookable()).size)

    @Test fun validate_rulesMustBeAccepted() =
        assertEquals(1, rules.validate(lottery, "w1", camp, listOf(day(12, 1)), 2, false, bookable()).size)

    @Test fun nextWinner_skipsDeclinedAndCurrentWinners() {
        val next = rules.nextWinner(lottery, "w1", Random(1))
        assertTrue(next == "a" || next == "b")
    }

    @Test fun nextWinner_nullWhenNobodyLeft() =
        assertNull(rules.nextWinner(lottery.copy(waitingList = listOf("w1")), "w1"))

    @Test fun matchScore_betterFitRanksFirst() {
        val far = camp.copy(id = "c2", location = "Jasper, AB")
        assertEquals("c1", matcher.rank(listOf(far, camp), Filter(location = "banff")).first().first.id)
    }
    @Test fun consecutive_acceptsRunAndRejectsGap() {
        assertTrue(rules.isConsecutive(listOf(day(12, 1), day(12, 2))))
        assertTrue(!rules.isConsecutive(listOf(day(12, 1), day(12, 20))))
    }
    @Test fun validate_gapIsRejected() =
        assertTrue(rules.validate(lottery, "w1", camp, listOf(day(12, 1), day(12, 20)), 2, true,
            listOf(rules.dayStart(day(12, 1)), rules.dayStart(day(12, 20)))).isNotEmpty())
}