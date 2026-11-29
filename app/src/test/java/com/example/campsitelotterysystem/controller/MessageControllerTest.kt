package com.example.campsitelotterysystem.controller

import com.example.campsitelotterysystem.db.MessageDB
import com.example.campsitelotterysystem.model.Message
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/**
 * Purpose : Unit tests for MessageController validation, sending, conversation lookup, and admin message logs (US 01.14.01, US 02.12.01, US 03.12.01).
 * Role : Uses a FakeMessageDB instead of Firestore to verify messaging business logic offline.
 * Outstanding issues : none
 */
class MessageControllerTest {

    private class FakeMessageDB(var shouldFail: Boolean = false) : MessageDB {
        val storedMessages = mutableListOf<Message>()

        override fun sendMessage(
            message: Message,
            onSuccess: (String) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            if (shouldFail) {
                onFailure(Exception("Simulated database failure"))
                return
            }
            val generatedId = "msg-${storedMessages.size + 1}"
            storedMessages.add(message.copy(id = generatedId))
            onSuccess(generatedId)
        }

        override fun getMessagesForReservation(
            reservationId: String,
            onSuccess: (List<Message>) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            if (shouldFail) {
                onFailure(Exception("Simulated database failure"))
                return
            }
            val thread = storedMessages
                .filter { it.reservationId == reservationId }
                .sortedBy { it.timestamp }
            onSuccess(thread)
        }

        override fun getAllMessageLogs(
            onSuccess: (List<Message>) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            if (shouldFail) {
                onFailure(Exception("Simulated database failure"))
                return
            }
            onSuccess(storedMessages.sortedByDescending { it.timestamp })
        }
    }

    @Test
    fun sendMessageTrimsContentAndSavesValidMessage() {
        val fakeDB = FakeMessageDB()
        val controller = MessageController(fakeDB)
        var savedId = ""

        controller.sendMessage(
            senderId = "entrant-1",
            recipientId = "owner-1",
            reservationId = "res-101",
            content = "  Hi! Is firewood available on site?  ",
            onSuccess = { savedId = it },
            onInvalid = { throw AssertionError("Expected valid message, got: $it") },
            onFailure = { throw it }
        )

        assertEquals("msg-1", savedId)
        assertEquals(1, fakeDB.storedMessages.size)
        assertEquals("Hi! Is firewood available on site?", fakeDB.storedMessages[0].content)
        assertEquals("entrant-1", fakeDB.storedMessages[0].senderId)
        assertEquals("owner-1", fakeDB.storedMessages[0].recipientId)
        assertEquals("res-101", fakeDB.storedMessages[0].reservationId)
    }

    @Test
    fun sendMessageRejectsBlankContent() {
        val fakeDB = FakeMessageDB()
        val controller = MessageController(fakeDB)
        var invalidReason = ""

        controller.sendMessage(
            senderId = "entrant-1",
            recipientId = "owner-1",
            reservationId = "res-101",
            content = "    ",
            onSuccess = { throw AssertionError("Blank message should not be sent") },
            onInvalid = { invalidReason = it },
            onFailure = { throw it }
        )

        assertEquals("Message cannot be empty.", invalidReason)
        assertTrue(fakeDB.storedMessages.isEmpty())
    }

    @Test
    fun sendMessageRejectsMissingSenderOrRecipient() {
        val fakeDB = FakeMessageDB()
        val controller = MessageController(fakeDB)
        var invalidReason = ""

        controller.sendMessage(
            senderId = "",
            recipientId = "owner-1",
            reservationId = "res-101",
            content = "Hello",
            onSuccess = { throw AssertionError("Missing sender should not succeed") },
            onInvalid = { invalidReason = it },
            onFailure = { throw it }
        )

        assertEquals("Both sender and recipient are required.", invalidReason)
        assertTrue(fakeDB.storedMessages.isEmpty())
    }

    @Test
    fun sendMessageRejectsBlankReservationId() {
        val fakeDB = FakeMessageDB()
        val controller = MessageController(fakeDB)
        var invalidReason = ""

        controller.sendMessage(
            senderId = "entrant-1",
            recipientId = "owner-1",
            reservationId = "",
            content = "Hello",
            onSuccess = { throw AssertionError("Missing reservationId should not succeed") },
            onInvalid = { invalidReason = it },
            onFailure = { throw it }
        )

        assertEquals("A valid reservation is required to send a message.", invalidReason)
        assertTrue(fakeDB.storedMessages.isEmpty())
    }

    @Test
    fun getMessagesForReservationFiltersAndSortsChronologically() {
        val fakeDB = FakeMessageDB()
        fakeDB.storedMessages.addAll(
            listOf(
                Message("m2", "owner-1", "entrant-1", "res-101", "Check-in is at 2 PM.", Date(2000L)),
                Message("m1", "entrant-1", "owner-1", "res-101", "What time is check-in?", Date(1000L)),
                Message("m3", "entrant-2", "owner-1", "res-999", "Different booking", Date(1500L))
            )
        )
        val controller = MessageController(fakeDB)
        var thread = emptyList<Message>()

        controller.getMessagesForReservation(
            reservationId = "res-101",
            onSuccess = { thread = it },
            onFailure = { throw it }
        )

        assertEquals(2, thread.size)
        assertEquals(listOf("m1", "m2"), thread.map { it.id })
    }

    @Test
    fun getAllMessageLogsReturnsAllMessagesNewestFirst() {
        val fakeDB = FakeMessageDB()
        fakeDB.storedMessages.addAll(
            listOf(
                Message("m1", "entrant-1", "owner-1", "res-101", "First message", Date(1000L)),
                Message("m2", "owner-2", "entrant-2", "res-202", "Second message", Date(3000L))
            )
        )
        val controller = MessageController(fakeDB)
        var logs = emptyList<Message>()

        controller.getAllMessageLogs(
            onSuccess = { logs = it },
            onFailure = { throw it }
        )

        assertEquals(2, logs.size)
        assertEquals(listOf("m2", "m1"), logs.map { it.id })
    }
}