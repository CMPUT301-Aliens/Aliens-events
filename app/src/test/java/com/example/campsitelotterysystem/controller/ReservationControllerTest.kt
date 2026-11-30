package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.db.LotteryDB
import com.example.campsitelotterysystem.db.NotificationDB
import com.example.campsitelotterysystem.db.ReservationDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

/**
 * Purpose: Unit tests for ReservationController validation, cost calculation, persistence, confirmation notifications,
 *          the #31 check-out fix, and cancellation confirmation by notification and CSV (US 01.07.02, #58).
 * Role: Uses fake DB implementations instead of Firestore to verify reservation confirmation logic offline.
 * Outstanding issues: none
 */

class ReservationControllerTest {

    private class FakeReservationDB : ReservationDB {
        val saved = mutableListOf<Reservation>()

        override fun addReservation(
            reservation: Reservation,
            onSuccess: (String) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            val id = "res-${saved.size + 1}"
            saved.add(reservation.copy(id = id))
            onSuccess(id)
        }

        override fun getReservationsByEntrant(
            entrantId: String,
            onSuccess: (List<Reservation>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(saved.filter { it.entrantId == entrantId })

        override fun getReservationsByOwner(
            ownerId: String,
            onSuccess: (List<Reservation>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(saved.filter { it.ownerId == ownerId })

        override fun getReservationByEntrant(
            userId: String,
            onSuccess: (List<Reservation>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = getReservationsByEntrant(userId, onSuccess, onFailure)

        override fun getReservationByOwner(
            ownerId: String,
            onSuccess: (List<Reservation>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = getReservationsByOwner(ownerId, onSuccess, onFailure)

        override fun getReservationBookedDates(
            campsiteId: String,
            onSuccess: (List<Reservation>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(saved.filter { it.campsiteId == campsiteId && it.status == "active" })

        override fun updateReservationStatus(
            reservation: Reservation,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            val index = saved.indexOfFirst { it.id == reservation.id }
            if (index < 0) {
                onFailure(IllegalArgumentException("Reservation not found"))
                return
            }
            saved[index] = reservation
            onSuccess()
        }

        override fun getReservation(
            id: String,
            onSuccess: (Reservation?) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(saved.find { it.id == id })
    }

    private class FakeNotificationDB : NotificationDB {
        val incoming = mutableListOf<Pair<String, Notification>>()
        val outgoing = mutableListOf<Pair<String, Notification>>()
        val sent = mutableListOf<Notification>()

        override fun saveIncomingNotification(
            recipientId: String,
            notification: Notification,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            incoming.add(recipientId to notification)
            onSuccess()
        }

        override fun saveOutgoingNotification(
            senderId: String,
            notification: Notification,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            outgoing.add(senderId to notification)
            onSuccess()
        }

        override fun logNotification(
            notification: Notification,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            sent.add(notification)
            onSuccess()
        }

        override fun getIncomingNotifications(
            userId: String,
            onSuccess: (List<Notification>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(emptyList())

        override fun getOutgoingNotifications(
            userId: String,
            onSuccess: (List<Notification>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(emptyList())

        override fun getAllNotificationLogs(
            onSuccess: (List<Notification>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(sent)
    }

    private class FakeUserDB(private val user: User?) : UserDB {
        override fun getUserById(userId: String, onSuccess: (User?) -> Unit, onFailure: (Exception) -> Unit) = onSuccess(user)
        override fun getOrCreateUser(deviceId: String, onSuccess: (User) -> Unit, onFailure: (Exception) -> Unit) {}
        override fun updateProfile(user: User, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun setNotificationPreference(userId: String, enabled: Boolean, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteProfile(userId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteOwnerProfile(ownerId: String, campsiteDB: CampsiteDB, lotteryDB: LotteryDB, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun getAllUsers(onSuccess: (List<User>) -> Unit, onFailure: (Exception) -> Unit) {}
    }

    @Test
    fun confirmReservationSavesCalculatesCostAndNotifies() {
        val resDB = FakeReservationDB()
        val notifDB = FakeNotificationDB()
        val entrant = User(deviceId = "user-1", notificationsEnabled = true)
        val controller = ReservationController(
            reservationDB = resDB,
            notificationController = NotificationController(notifDB),
            userDB = FakeUserDB(entrant)
        )

        // reservedDates holds the NIGHTS picked (as on the win screen): two nights in a row.
        val firstNight = Date(1_000_000L)
        val secondNight = Date(1_000_000L + 86_400_000L)
        var confirmed: Reservation? = null

        controller.confirmReservation(
            reservation = Reservation(
                entrantId = "user-1",
                ownerId = "owner-1",
                campsiteId = "camp-1",
                campsiteName = "Banff Pine Ridge",
                campsiteLocation = "Banff, AB",
                reservedDates = listOf(firstNight, secondNight),
                numberOfGuests = 2,
                rulesAccepted = true
            ),
            pricePerNight = 50.0,
            onSuccess = { confirmed = it },
            onInvalid = { throw AssertionError("Expected valid reservation, got: $it") },
            onFailure = { throw it }
        )

        assertEquals("res-1", confirmed?.id)
        assertEquals("active", confirmed?.status)
        // 2 nights x $50. (Before the #31 fix this came out as $50, charging only one night.)
        assertEquals(100.0, confirmed?.totalCost ?: 0.0, 0.01)
        assertEquals(1, resDB.saved.size)
        assertEquals(1, notifDB.sent.size)
    }

    @Test
    fun confirmReservationRejectsWhenRulesNotAccepted() {
        val controller = ReservationController(
            reservationDB = FakeReservationDB(),
            notificationController = NotificationController(FakeNotificationDB()),
            userDB = FakeUserDB(null)
        )

        var validationErrors: List<String> = emptyList()
        controller.confirmReservation(
            reservation = Reservation(
                entrantId = "user-1",
                campsiteId = "camp-1",
                reservedDates = listOf(Date()),
                numberOfGuests = 2,
                rulesAccepted = false
            ),
            onSuccess = { throw AssertionError("Should not confirm without accepting rules") },
            onInvalid = { validationErrors = it },
            onFailure = { throw it }
        )

        assertTrue(validationErrors.any { it.contains("accept the campsite rules") })
    }

    @Test
    fun cancelReservationUpdatesOwnActiveReservationToCancelled() {
        val resDB = FakeReservationDB()
        val reservation = Reservation(
            id = "res-1",
            entrantId = "user-1",
            status = "active",
            checkIn = Date(20_000L),
            checkOut = Date(30_000L)
        )
        resDB.saved.add(reservation)

        val controller = ReservationController(
            reservationDB = resDB,
            notificationController = NotificationController(FakeNotificationDB()),
            userDB = FakeUserDB(null)
        )

        var succeeded = false
        controller.cancelReservation(
            reservation = reservation,
            entrantId = "user-1",
            onSuccess = { succeeded = true },
            onInvalid = { throw AssertionError("Unexpected validation error: $it") },
            onFailure = { throw it }
        )

        assertTrue(succeeded)
        assertEquals("cancelled", resDB.saved.single().status)
    }

    @Test
    fun cancelReservationRejectsAnotherEntrantsReservation() {
        val resDB = FakeReservationDB()
        val reservation = Reservation(
            id = "res-2",
            entrantId = "user-1",
            status = "active"
        )
        resDB.saved.add(reservation)

        val controller = ReservationController(
            reservationDB = resDB,
            notificationController = NotificationController(FakeNotificationDB()),
            userDB = FakeUserDB(null)
        )

        var validationError: String? = null
        controller.cancelReservation(
            reservation = reservation,
            entrantId = "user-2",
            onSuccess = { throw AssertionError("Another entrant must not cancel this reservation") },
            onInvalid = { validationError = it },
            onFailure = { throw it }
        )

        assertTrue(validationError?.contains("your own reservations") == true)
        assertEquals("active", resDB.saved.single().status)
    }

    @Test
    fun cancelReservationRejectsNonActiveReservation() {
        val resDB = FakeReservationDB()
        val reservation = Reservation(
            id = "res-3",
            entrantId = "user-1",
            status = "past"
        )
        resDB.saved.add(reservation)

        val controller = ReservationController(
            reservationDB = resDB,
            notificationController = NotificationController(FakeNotificationDB()),
            userDB = FakeUserDB(null)
        )

        var validationError: String? = null
        controller.cancelReservation(
            reservation = reservation,
            entrantId = "user-1",
            onSuccess = { throw AssertionError("A past reservation must not be cancelled") },
            onInvalid = { validationError = it },
            onFailure = { throw it }
        )

        assertTrue(validationError?.contains("Only active reservations") == true)
        assertEquals("past", resDB.saved.single().status)
    }

    @Test
    fun splitReservationStatusSeparatesActivePastCancelledAndRejectedReservations() {
        val now = Date(10_000L)
        val reservations = listOf(
            Reservation(
                id = "active-1",
                status = "active",
                checkIn = Date(20_000L),
                checkOut = Date(30_000L)
            ),
            Reservation(
                id = "past-by-date",
                status = "active",
                checkIn = Date(1_000L),
                checkOut = Date(9_000L)
            ),
            Reservation(
                id = "past-by-status",
                status = "past",
                checkIn = Date(20_000L),
                checkOut = Date(30_000L)
            ),
            Reservation(id = "cancelled-1", status = "cancelled"),
            Reservation(id = "rejected-1", status = "rejected")
        )

        val controller = ReservationController(
            reservationDB = FakeReservationDB(),
            notificationController = NotificationController(FakeNotificationDB()),
            userDB = FakeUserDB(null)
        )

        val result = controller.splitReservationStatus(reservations, now)

        assertEquals(setOf("active-1"), result.active.map { it.id }.toSet())
        assertEquals(
            setOf("past-by-date", "past-by-status"),
            result.past.map { it.id }.toSet()
        )
        assertEquals(
            setOf("cancelled-1", "rejected-1"),
            result.cancelled.map { it.id }.toSet()
        )
    }

    // ==================================================================================
    //  Added tests: #31 check-out fix, cancelling, and #58 cancellation notification + CSV
    // ==================================================================================


    // ------------------------------------------------------------------ fakes

    /** Remembers saved reservations; updateReservationStatus changes status / refund like Firestore's update(). */
    private class StoreReservationDB : ReservationDB {
        val store = linkedMapOf<String, Reservation>()
        val statusUpdates = mutableListOf<Reservation>()
        private var nextId = 1

        override fun addReservation(reservation: Reservation, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit) {
            val id = reservation.id.ifBlank { "res-${nextId++}" }
            store[id] = reservation.copy(id = id)
            onSuccess(id)
        }

        override fun getReservationsByEntrant(entrantId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit) =
            onSuccess(store.values.filter { it.entrantId == entrantId })

        override fun getReservationsByOwner(ownerId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit) =
            onSuccess(store.values.toList())

        override fun getReservationByEntrant(userId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit) =
            getReservationsByEntrant(userId, onSuccess, onFailure)

        override fun getReservationByOwner(ownerId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit) =
            getReservationsByOwner(ownerId, onSuccess, onFailure)

        override fun getReservationBookedDates(campsiteId: String, onSuccess: (List<Reservation>) -> Unit, onFailure: (Exception) -> Unit) =
            onSuccess(store.values.filter { it.campsiteId == campsiteId && it.status == "active" })

        override fun updateReservationStatus(reservation: Reservation, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            val saved = store[reservation.id] ?: return onFailure(Exception("No reservation ${reservation.id}"))
            statusUpdates.add(reservation)
            store[reservation.id] = saved.copy(
                status = reservation.status,
                refunded = reservation.refunded,
                refundStatus = if (reservation.refunded) "refunded" else reservation.refundStatus
            )
            onSuccess()
        }

        override fun getReservation(id: String, onSuccess: (Reservation?) -> Unit, onFailure: (Exception) -> Unit) =
            onSuccess(store[id])
    }

    /** Records every notification that would be saved. */
    private class RecordingNotificationDB : NotificationDB {
        val incoming = mutableListOf<Pair<String, Notification>>()
        val outgoing = mutableListOf<Pair<String, Notification>>()
        val logged = mutableListOf<Notification>()

        override fun saveIncomingNotification(recipientId: String, notification: Notification, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            incoming.add(recipientId to notification); onSuccess()
        }

        override fun saveOutgoingNotification(senderId: String, notification: Notification, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            outgoing.add(senderId to notification); onSuccess()
        }

        override fun logNotification(notification: Notification, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            logged.add(notification); onSuccess()
        }

        override fun getAllNotificationLogs(onSuccess: (List<Notification>) -> Unit, onFailure: (Exception) -> Unit) = onSuccess(logged)
        override fun getIncomingNotifications(recipientId: String, onSuccess: (List<Notification>) -> Unit, onFailure: (Exception) -> Unit) =
            onSuccess(incoming.filter { it.first == recipientId }.map { it.second })
        override fun getOutgoingNotifications(senderId: String, onSuccess: (List<Notification>) -> Unit, onFailure: (Exception) -> Unit) =
            onSuccess(outgoing.filter { it.first == senderId }.map { it.second })
    }

    private class MapUserDB : UserDB {
        val users = mutableMapOf<String, User>()
        override fun getUserById(userId: String, onSuccess: (User?) -> Unit, onFailure: (Exception) -> Unit) = onSuccess(users[userId])
        override fun getOrCreateUser(deviceId: String, onSuccess: (User) -> Unit, onFailure: (Exception) -> Unit) {}
        override fun updateProfile(user: User, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun setNotificationPreference(userId: String, enabled: Boolean, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteProfile(userId: String, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun deleteOwnerProfile(ownerId: String, campsiteDB: CampsiteDB, lotteryDB: LotteryDB, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {}
        override fun getAllUsers(onSuccess: (List<User>) -> Unit, onFailure: (Exception) -> Unit) {}
    }

    // ------------------------------------------------------------------ test data

    private val avery = "5f2a9c81d3e04b76"
    private val maya = "3f2b8c1e0a7d4f65"

    /** A local date in November 2026 at midnight. */
    private fun nov(day: Int): Date = Calendar.getInstance().apply { clear(); set(2026, Calendar.NOVEMBER, day) }.time

    private val reservationDB = StoreReservationDB()
    private val notificationDB = RecordingNotificationDB()
    private val userDB = MapUserDB().apply {
        users[avery] = User(deviceId = avery, name = "Avery", notificationsEnabled = true)
        users[maya] = User(deviceId = maya, name = "Maya", notificationsEnabled = false)
    }
    private val controller = ReservationController(reservationDB, NotificationController(notificationDB), userDB)

    /** Avery books the nights of Nov 4 and Nov 5 at Lake Louise Pine Camp. */
    private val request = Reservation(
        entrantId = avery,
        campsiteId = "campsite-1",
        campsiteName = "Lake Louise Pine Camp",
        campsiteLocation = "Banff, AB",
        reservedDates = listOf(nov(4), nov(5)),
        numberOfGuests = 2,
        rulesAccepted = true
    )

    private fun confirm(reservation: Reservation = request, price: Double = 85.0): Reservation {
        var saved: Reservation? = null
        controller.confirmReservation(
            reservation, price,
            onSuccess = { saved = it },
            onInvalid = { throw AssertionError("should be valid: $it") },
            onFailure = { throw it }
        )
        return saved!!
    }

    private fun confirmErrors(reservation: Reservation): List<String> {
        var errors = emptyList<String>()
        controller.confirmReservation(
            reservation, 85.0,
            onSuccess = { throw AssertionError("should not be saved") },
            onInvalid = { errors = it },
            onFailure = { throw it }
        )
        return errors
    }

    /** Cancels and returns the invalid message, or null if it worked. */
    private fun cancel(reservation: Reservation, entrantId: String): String? {
        var problem: String? = null
        controller.cancelReservation(
            reservation, entrantId,
            onSuccess = {},
            onInvalid = { problem = it },
            onFailure = { throw it }
        )
        return problem
    }

    // ------------------------------------------------------------------ confirming (US 01.05.01, #31 fix)

    @Test
    fun confirmedReservationIsSavedAsActiveWithAnId() {
        val saved = confirm()
        assertTrue(saved.id.isNotBlank())
        assertEquals("active", saved.status)
        assertEquals(saved, reservationDB.store[saved.id])
    }

    @Test
    fun checkInIsTheFirstNight() {
        assertEquals(nov(4), confirm().checkIn)
    }

    @Test
    fun checkOutIsTheMorningAfterTheLastNight() {
        // Nights of Nov 4 and Nov 5 -> leave the morning of Nov 6.
        assertEquals(nov(6), confirm().checkOut)
    }

    @Test
    fun nightsPickedOutOfOrderStillGiveTheRightStay() {
        val saved = confirm(request.copy(reservedDates = listOf(nov(5), nov(4))))
        assertEquals(nov(4), saved.checkIn)
        assertEquals(nov(6), saved.checkOut)
        assertEquals(listOf(nov(4), nov(5)), saved.reservedDates)
    }

    @Test
    fun oneNightStayChecksOutTheNextDay() {
        val saved = confirm(request.copy(reservedDates = listOf(nov(4))))
        assertEquals(nov(4), saved.checkIn)
        assertEquals(nov(5), saved.checkOut)
    }

    @Test
    fun everyNightBookedShowsAsBooked() {
        // Before the fix, Nov 5 (the last night) was missing here, so it could be double-booked.
        assertEquals(listOf(nov(4), nov(5)), controller.bookedDays(listOf(confirm())))
    }

    @Test
    fun anotherBookingOnTheLastNightIsBlocked() {
        val existing = listOf(confirm())
        assertFalse(controller.isDateRangeFree(nov(5), nov(6), existing))
    }

    @Test
    fun bookingStartingOnCheckOutDayIsAllowed() {
        val existing = listOf(confirm())
        assertTrue(controller.isDateRangeFree(nov(6), nov(7), existing))
    }

    @Test
    fun costIsPricePerNightTimesNights() {
        assertEquals(170.0, confirm(price = 85.0).totalCost, 0.001)
    }

    @Test
    fun givenTotalCostIsKept() {
        assertEquals(200.0, confirm(request.copy(totalCost = 200.0)).totalCost, 0.001)
    }

    @Test
    fun atLeastOneGuestIsNeeded() {
        assertTrue("At least 1 guest is required." in confirmErrors(request.copy(numberOfGuests = 0)))
    }

    @Test
    fun entrantAndCampsiteAreNeeded() {
        val errors = confirmErrors(request.copy(entrantId = "", campsiteId = ""))
        assertTrue("Entrant ID is required." in errors)
        assertTrue("Campsite ID is required." in errors)
    }

    @Test
    fun confirmingSendsAConfirmationNotification() {
        val saved = confirm()
        val (recipient, notification) = notificationDB.incoming.single()
        assertEquals(avery, recipient)
        assertEquals("reservation_confirmation", notification.type)
        assertTrue(notification.messageContent.contains(saved.id))
    }

    // ------------------------------------------------------------------ cancelling (US 01.07.01)

    @Test
    fun entrantCanCancelTheirOwnActiveReservation() {
        val saved = confirm()
        assertEquals(null, cancel(saved, avery))
        assertEquals("cancelled", reservationDB.store.getValue(saved.id).status)
    }

    @Test
    fun blankEntrantCannotCancel() {
        assertEquals("You can only cancel your own reservations.", cancel(confirm(), ""))
    }

    @Test
    fun onlyActiveReservationsCanBeCancelled() {
        val saved = confirm()
        cancel(saved, avery)
        val again = cancel(reservationDB.store.getValue(saved.id), avery)
        assertEquals("Only active reservations can be cancelled.", again)
        assertEquals(1, reservationDB.statusUpdates.size)
    }

    @Test
    fun cancelledReservationMovesToTheCancelledList() {
        val saved = confirm()
        cancel(saved, avery)
        var lists = ReservationLists()
        controller.getEntrantReservations(avery, onSuccess = { lists = it }, onFailure = { throw it })
        assertTrue(lists.active.isEmpty())
        assertEquals(listOf(saved.id), lists.cancelled.map { it.id })
    }

    @Test
    fun cancelledNightsAreFreeAgain() {
        val saved = confirm()
        cancel(saved, avery)
        var free = false
        controller.getBookedDates("campsite-1", onSuccess = { free = it.isEmpty() }, onFailure = { throw it })
        assertTrue(free)
    }

    // ------------------------------------------------------------------ cancellation notification (US 01.07.02, #58)

    @Test
    fun cancellingSendsACancellationNotification() {
        val saved = confirm()
        notificationDB.incoming.clear()

        cancel(saved, avery)

        val (recipient, notification) = notificationDB.incoming.single()
        assertEquals(avery, recipient)
        assertEquals("reservation_cancellation", notification.type)
        assertEquals("system", notification.senderId)
        assertEquals(listOf(avery), notification.recipientIds)
        assertTrue(notification.messageContent.contains("Lake Louise Pine Camp"))
        assertTrue(notification.messageContent.contains(saved.id))
        assertTrue(notification.messageContent.contains("cancelled"))
    }

    @Test
    fun cancellationIsLoggedForTheAdmin() {
        val saved = confirm()
        notificationDB.logged.clear()
        cancel(saved, avery)
        assertEquals(listOf("reservation_cancellation"), notificationDB.logged.map { it.type })
    }

    @Test
    fun entrantWithNotificationsOffGetsNoCancellationNotification() {
        val saved = confirm(request.copy(entrantId = maya))
        notificationDB.incoming.clear()
        notificationDB.logged.clear()

        assertEquals(null, cancel(saved, maya))

        assertTrue(notificationDB.incoming.isEmpty())
        // ...but the admin log still records it.
        assertEquals(1, notificationDB.logged.size)
    }

    @Test
    fun noNotificationWhenCancelIsRejected() {
        val saved = confirm()
        notificationDB.incoming.clear()
        cancel(saved, maya)
        assertTrue(notificationDB.incoming.isEmpty())
    }

    // ------------------------------------------------------------------ cancellation CSV (US 01.07.02, #58)

    private val cancelledAt: Date = Calendar.getInstance().apply { clear(); set(2026, Calendar.NOVEMBER, 2, 14, 30) }.time

    private fun csvLines(reservation: Reservation) =
        controller.buildCancellationCsv(reservation, cancelledAt).split("\n")

    @Test
    fun csvHasAHeaderAndOneRow() {
        val lines = csvLines(confirm())
        assertEquals(2, lines.size)
        assertEquals(
            "Booking ID,Campsite,Location,Check-in,Check-out,Guests,Total Cost,Status,Refund,Cancelled At",
            lines[0]
        )
    }

    @Test
    fun csvRowHasTheBookingDetails() {
        val saved = confirm()
        assertEquals(
            "\"${saved.id}\",\"Lake Louise Pine Camp\",\"Banff, AB\",\"2026-11-04\",\"2026-11-06\"," +
                    "\"2\",\"170.00\",\"Cancelled\",\"Not refunded\",\"2026-11-02 14:30\"",
            csvLines(saved)[1]
        )
    }

    @Test
    fun csvShowsWhenARefundWasIssued() {
        val refunded = confirm().copy(refunded = true)
        assertTrue(csvLines(refunded)[1].contains("\"Refunded\""))
    }

    @Test
    fun csvKeepsCommasAndQuotesInsideOneCell() {
        val tricky = confirm().copy(campsiteName = "Bob's \"Best\" Camp, North")
        // Quotes are doubled and the whole value stays in one quoted cell.
        assertTrue(csvLines(tricky)[1].contains("\"Bob's \"\"Best\"\" Camp, North\""))
    }

    @Test
    fun csvUsesCheckInAndCheckOutWhenNoNightsAreListed() {
        val old = confirm().copy(reservedDates = emptyList(), checkIn = nov(10), checkOut = nov(12))
        val row = csvLines(old)[1]
        assertTrue(row.contains("\"2026-11-10\",\"2026-11-12\""))
    }

    // ------------------------------------------------------------------ lists and owner rejection

    @Test
    fun ownerRejectingRefundsTheReservation() {
        val saved = confirm()
        var problem: String? = null
        controller.rejectReservation(saved, onSuccess = {}, onInvalid = { problem = it }, onFailure = { throw it })

        val after = reservationDB.store.getValue(saved.id)
        assertEquals(null, problem)
        assertEquals("rejected", after.status)
        assertTrue(after.refunded)
    }

    @Test
    fun ownerCannotRejectACancelledReservation() {
        val saved = confirm()
        cancel(saved, avery)
        var problem: String? = null
        controller.rejectReservation(
            reservationDB.store.getValue(saved.id),
            onSuccess = { throw AssertionError("should not reject") },
            onInvalid = { problem = it },
            onFailure = { throw it }
        )
        assertEquals("Only active reservations can be rejected.", problem)
    }
}
