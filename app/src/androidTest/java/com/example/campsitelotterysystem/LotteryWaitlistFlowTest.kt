package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.db.LotteryDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import kotlin.random.Random

/**
 * Unit tests for the whole waitlist-to-winner flow (US 01.02.01, 01.02.02, 01.03.01, 01.03.02, 01.04.x):
 * entrants join and leave the waitlist, registration closes, the draw picks winners only from the
 * waitlist, and only winners can book during the booking period.
 *
 * Uses an in-memory LotteryDB that behaves like Firestore: joining adds to the SAVED waitlist,
 * and updateLottery replaces the saved lottery, so each step sees the result of the one before.
 */
class LotteryWaitlistFlowTest {

    /** In-memory LotteryDB. Unlike a plain recorder, it keeps the saved lotteries up to date. */
    private class InMemoryLotteryDB : LotteryDB {
        val store = linkedMapOf<String, Lottery>()
        var updateCount = 0
        private var nextId = 1

        override fun addLottery(lottery: Lottery, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit) {
            val id = "lottery-${nextId++}"
            store[id] = lottery.copy(id = id)
            onSuccess(id)
        }

        override fun updateLottery(lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            if (lottery.id !in store) return onFailure(Exception("No lottery ${lottery.id}"))
            store[lottery.id] = lottery
            updateCount++
            onSuccess()
        }

        override fun updateLotteryDetails(lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            val saved = store[lottery.id] ?: return onFailure(Exception("No lottery ${lottery.id}"))
            store[lottery.id] = saved.copy(
                campsiteIds = lottery.campsiteIds,
                registrationStartDate = lottery.registrationStartDate,
                registrationEndDate = lottery.registrationEndDate,
                bookingStartDate = lottery.bookingStartDate,
                bookingEndDate = lottery.bookingEndDate,
                numberOfWinners = lottery.numberOfWinners,
                waitlistCapacity = lottery.waitlistCapacity
            )
            onSuccess()
        }

        override fun removeAllLotteriesByOwner(ownerId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            store.values.removeAll { it.ownerId == ownerId }
            onSuccess()
        }

        override fun getLotteriesWithUserInWaitlist(userId: String, onSuccess: (List<Lottery>) -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess(store.values.filter { userId in it.waitingList })
        }

        // Like Firestore's arrayUnion / arrayRemove: works on the SAVED list, not the copy passed in.
        override fun addUserToLottery(userId: String, lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            val saved = store[lottery.id] ?: return onFailure(Exception("No lottery ${lottery.id}"))
            if (userId !in saved.waitingList) store[lottery.id] = saved.copy(waitingList = saved.waitingList + userId)
            onSuccess()
        }

        override fun removeUserFromLottery(userId: String, lottery: Lottery, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            val saved = store[lottery.id] ?: return onFailure(Exception("No lottery ${lottery.id}"))
            store[lottery.id] = saved.copy(waitingList = saved.waitingList - userId)
            onSuccess()
        }

        override fun getLotteryById(lotteryId: String, onSuccess: (Lottery?) -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess(store[lotteryId])
        }

        override fun getLotteryForCampsite(campsiteId: String, onSuccess: (Lottery?) -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess(store.values.firstOrNull { campsiteId in it.campsiteIds && it.status != "closed" })
        }
    }

    private class FakeUserDB : UserDB {
        override fun getUserById(userId: String, onSuccess: (User?) -> Unit, onFailure: (Exception) -> Unit) = onSuccess(null)
        override fun getOrCreateUser(deviceId: String, onSuccess: (User) -> Unit, onFailure: (Exception) -> Unit) {}
        override fun updateProfile(user: User, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun setNotificationPreference(userId: String, enabled: Boolean, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteProfile(userId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteOwnerProfile(ownerId: String, campsiteDB: CampsiteDB, lotteryDB: LotteryDB, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun getAllUsers(onSuccess: (List<User>) -> Unit, onFailure: (Exception) -> Unit) {}
    }

    // Entrants are identified by their Android device ID, as in LotteryControllerTest.
    private val avery = "5f2a9c81d3e04b76"
    private val maya = "3f2b8c1e0a7d4f65"
    private val jordan = "c81e728d9d4c2f63"
    private val sofia = "a87ff679a2f3e71d"
    private val liam = "e4da3b7fbbce2345"
    private val stranger = "b6d767d2f8ed5d21"

    // Registration 1000-2000, booking 3000-4000, 2 winners.
    private val newLottery = Lottery(
        ownerId = "9e107d9d372bb682",
        campsiteIds = listOf("campsite-1"),
        numberOfWinners = 2,
        registrationStartDate = Date(1000),
        registrationEndDate = Date(2000),
        bookingStartDate = Date(3000),
        bookingEndDate = Date(4000)
    )

    private val during = Date(1500)     // registration open
    private val afterEnd = Date(2500)   // registration over, before booking
    private val booking = Date(3500)    // booking open

    private val db = InMemoryLotteryDB()
    private val controller = LotteryController(db, FakeUserDB())

    // ------------------------------------------------------------------ helpers

    private fun create(lottery: Lottery = newLottery): String {
        var id = ""
        controller.createLotteryListing(
            lottery,
            onSuccess = { id = it },
            onInvalid = { throw AssertionError("lottery should be valid: $it") },
            onFailure = { throw it }
        )
        return id
    }

    private fun saved(id: String): Lottery = db.store.getValue(id)

    /** Joins with the latest saved lottery, as the details screen does. Returns the error, or null if it worked. */
    private fun join(id: String, user: String, now: Date = during): String? {
        var error: String? = null
        controller.joinWaitingList(
            user, saved(id), now,
            onSuccess = {},
            onInvalid = { error = it },
            onFailure = { throw it }
        )
        return error
    }

    private fun leave(id: String, user: String) {
        controller.leaveWaitingList(user, saved(id), onSuccess = {}, onFailure = { throw it })
    }

    private fun draw(id: String, now: Date = afterEnd): Lottery {
        var result: Lottery? = null
        controller.drawIfReady(saved(id), now, onSuccess = { result = it }, onFailure = { throw it })
        return result!!
    }

    // ------------------------------------------------------------------ joining and leaving (US 01.02.01 / 01.02.02)

    @Test
    fun entrantWhoJoinsIsOnTheSavedWaitlist() {
        val id = create()
        assertNull(join(id, avery))
        assertEquals(listOf(avery), saved(id).waitingList)
    }

    @Test
    fun entrantsAreKeptInTheOrderTheyJoined() {
        val id = create()
        listOf(avery, maya, jordan).forEach { assertNull(join(id, it)) }
        assertEquals(listOf(avery, maya, jordan), saved(id).waitingList)
    }

    @Test
    fun leavingRemovesOnlyThatEntrant() {
        val id = create()
        listOf(avery, maya, jordan).forEach { join(id, it) }
        leave(id, maya)
        assertEquals(listOf(avery, jordan), saved(id).waitingList)
    }

    @Test
    fun entrantCanRejoinAfterLeaving() {
        val id = create()
        join(id, avery)
        leave(id, avery)
        assertNull(join(id, avery))
        assertEquals(listOf(avery), saved(id).waitingList)
    }

    @Test
    fun cannotJoinBeforeRegistrationOpens() {
        val id = create()
        assertEquals("Registration for this lottery is not currently open.", join(id, avery, Date(999)))
        assertTrue(saved(id).waitingList.isEmpty())
    }

    @Test
    fun canJoinAtTheExactRegistrationEnd() {
        val id = create()
        assertNull(join(id, avery, Date(2000)))
    }

    @Test
    fun cannotJoinAfterRegistrationEnds() {
        val id = create()
        assertEquals("Registration for this lottery is not currently open.", join(id, avery, Date(2001)))
        assertTrue(saved(id).waitingList.isEmpty())
    }

    @Test
    fun fullWaitlistTurnsAwayTheNextEntrant() {
        val id = create(newLottery.copy(waitlistCapacity = 2))
        assertNull(join(id, avery))
        assertNull(join(id, maya))
        assertEquals("This lottery's waiting list is full.", join(id, jordan))
        assertEquals(listOf(avery, maya), saved(id).waitingList)
    }

    @Test
    fun spotOpensUpWhenSomeoneLeavesAFullWaitlist() {
        val id = create(newLottery.copy(waitlistCapacity = 2))
        join(id, avery)
        join(id, maya)
        leave(id, avery)
        assertNull(join(id, jordan))
        assertEquals(listOf(maya, jordan), saved(id).waitingList)
    }

    // ------------------------------------------------------------------ the draw (US 01.03.01 / 01.03.02)

    @Test
    fun drawDoesNotRunWhileRegistrationIsOpen() {
        val id = create()
        listOf(avery, maya, jordan).forEach { join(id, it) }

        val result = draw(id, now = Date(2000)) // exact end: still open

        assertEquals("open", result.status)
        assertTrue(result.winners.isEmpty())
        assertEquals(0, db.updateCount)
    }

    @Test
    fun drawPicksExactlyNumberOfWinnersAndSavesThem() {
        val id = create()
        listOf(avery, maya, jordan, sofia, liam).forEach { join(id, it) }

        val result = draw(id)

        assertEquals("drawn", result.status)
        assertEquals(2, result.winners.size)
        assertEquals(result.winners, saved(id).winners)
        assertEquals("drawn", saved(id).status)
    }

    @Test
    fun everyWinnerCameFromTheWaitlist() {
        val id = create()
        listOf(avery, maya, jordan, sofia).forEach { join(id, it) }

        val result = draw(id)

        assertTrue(result.winners.all { it in result.waitingList })
        assertEquals(result.winners.size, result.winners.distinct().size)
    }

    @Test
    fun entrantWhoNeverJoinedCannotWin() {
        val id = create(newLottery.copy(numberOfWinners = 10))
        listOf(avery, maya).forEach { join(id, it) }

        assertFalse(stranger in draw(id).winners)
    }

    @Test
    fun entrantWhoLeftBeforeTheDrawCannotWin() {
        val id = create(newLottery.copy(numberOfWinners = 3))
        listOf(avery, maya, jordan).forEach { join(id, it) }
        leave(id, maya)

        val result = draw(id)

        assertEquals(setOf(avery, jordan), result.winners.toSet())
        assertFalse(maya in result.winners)
    }

    @Test
    fun fewerEntrantsThanSpotsMeansEveryoneWins() {
        val id = create(newLottery.copy(numberOfWinners = 5))
        listOf(avery, maya).forEach { join(id, it) }

        assertEquals(setOf(avery, maya), draw(id).winners.toSet())
    }

    @Test
    fun emptyWaitlistGivesNoWinners() {
        val id = create()
        val result = draw(id)

        assertEquals("drawn", result.status)
        assertTrue(result.winners.isEmpty())
    }

    @Test
    fun everyEntrantEitherWinsOrLosesNeverBoth() {
        val id = create()
        val entrants = listOf(avery, maya, jordan, sofia, liam)
        entrants.forEach { join(id, it) }

        val result = draw(id)
        val losers = result.waitingList - result.winners.toSet()

        assertEquals(2, result.winners.size)
        assertEquals(3, losers.size)
        assertTrue(result.winners.intersect(losers.toSet()).isEmpty())
        assertEquals(entrants.toSet(), (result.winners + losers).toSet())
    }

    @Test
    fun drawOnlyHappensOnce() {
        val id = create()
        listOf(avery, maya, jordan, sofia).forEach { join(id, it) }

        val first = draw(id)
        val second = draw(id, now = Date(2600))

        assertEquals(first.winners, second.winners)
        assertEquals(1, db.updateCount)
    }

    @Test
    fun nobodyCanJoinAfterTheDraw() {
        val id = create()
        join(id, avery)
        draw(id)

        // Even inside the registration dates, a drawn lottery is closed to new entrants.
        assertEquals("Registration for this lottery is not currently open.", join(id, maya, during))
    }

    @Test
    fun drawIsFairOverManyRuns() {
        // With 5 entrants and 2 spots, every entrant should win sometimes and lose sometimes.
        val entrants = listOf(avery, maya, jordan, sofia, liam)
        val wins = entrants.associateWith { 0 }.toMutableMap()
        repeat(500) { seed ->
            controller.pickWinners(entrants, 2, Random(seed)).forEach { wins[it] = wins.getValue(it) + 1 }
        }
        // Expected about 200 wins each (500 runs * 2/5).
        wins.forEach { (entrant, count) ->
            assertTrue("$entrant won $count times", count in 120..280)
        }
    }

    // ------------------------------------------------------------------ after the draw: who can book (US 01.04.x)

    @Test
    fun winnerCanBookDuringTheBookingPeriod() {
        val id = create(newLottery.copy(numberOfWinners = 1))
        join(id, avery)
        val result = draw(id)

        assertTrue(controller.validateBookingConfirmation(result, avery, booking).isEmpty())
        assertTrue(result.isBookingOpen(booking))
    }

    @Test
    fun loserCannotBook() {
        val id = create(newLottery.copy(numberOfWinners = 1))
        join(id, avery)
        join(id, maya)
        val result = draw(id)
        val loser = (result.waitingList - result.winners.toSet()).single()

        assertEquals(
            listOf("Only lottery winners can confirm a reservation."),
            controller.validateBookingConfirmation(result, loser, booking)
        )
    }

    @Test
    fun winnerMustWaitForTheBookingPeriod() {
        val id = create(newLottery.copy(numberOfWinners = 1))
        join(id, avery)
        val result = draw(id)

        assertEquals(
            listOf("The booking period hasn't started yet."),
            controller.validateBookingConfirmation(result, avery, afterEnd)
        )
        assertFalse(result.isBookingOpen(afterEnd))
    }

    @Test
    fun winnerCannotBookAfterTheBookingPeriod() {
        val id = create(newLottery.copy(numberOfWinners = 1))
        join(id, avery)
        val result = draw(id)

        assertEquals(
            listOf("The booking period has ended."),
            controller.validateBookingConfirmation(result, avery, Date(4001))
        )
    }

    @Test
    fun winnerPassesTheBookingRulesAndLoserDoesNot() {
        val rules = BookingRules()
        val night = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 4, 0, 0, 0); set(Calendar.MILLISECOND, 0) }.time
        val campsite = Campsite(id = "campsite-1", name = "Lake Louise Pine Camp", maximumOccupancy = 4, availableDates = listOf(night))

        val id = create(newLottery.copy(numberOfWinners = 1))
        join(id, avery)
        join(id, maya)
        val result = draw(id)
        val winner = result.winners.single()
        val loser = (result.waitingList - result.winners.toSet()).single()

        assertTrue(rules.validate(result, winner, campsite, listOf(night), 2, true, listOf(night)).isEmpty())
        assertTrue("Only lottery winners can reserve." in rules.validate(result, loser, campsite, listOf(night), 2, true, listOf(night)))
    }

    @Test
    fun declinedWinnerIsReplacedBySomeoneWhoLost() {
        val id = create(newLottery.copy(numberOfWinners = 2))
        listOf(avery, maya, jordan, sofia).forEach { join(id, it) }
        val result = draw(id)
        val declined = result.winners.first()
        val losers = (result.waitingList - result.winners.toSet()).toSet()

        val replacement = BookingRules().nextWinner(result, declined, Random(7))

        assertNotNull(replacement)
        assertTrue(replacement!! in losers)
    }
}