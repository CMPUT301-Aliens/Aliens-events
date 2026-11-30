package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.campsitelotterysystem.controller.MessageController
import com.example.campsitelotterysystem.db.MessageDB
import com.example.campsitelotterysystem.model.Message
import com.example.campsitelotterysystem.ui.MessageScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.Date

/**
 * Purpose : UI tests for MessageScreen (US 01.14.01 & US 02.12.01)
 * Role : Verifies empty state, thread rendering, sending a new message, and missing reservation ID handling
 * Outstanding issues : none
 * Updated for the restyled chat (bubbles without sender labels, "Message <name>" box),
 * with help from AI - Claude - 2026-11-30.
 */
class MessageScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeMessageDB(initialMessages: List<Message> = emptyList()) : MessageDB {
        val messages = initialMessages.toMutableList()

        override fun sendMessage(
            message: Message,
            onSuccess: (String) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            val id = "msg-${messages.size + 1}"
            messages.add(message.copy(id = id))
            onSuccess(id)
        }

        override fun getMessagesForReservation(
            reservationId: String,
            onSuccess: (List<Message>) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            onSuccess(messages.filter { it.reservationId == reservationId }.sortedBy { it.timestamp })
        }

        override fun getAllMessageLogs(
            onSuccess: (List<Message>) -> Unit,
            onFailure: (Exception) -> Unit
        ) {
            onSuccess(messages.sortedByDescending { it.timestamp })
        }
    }

    private val title = "Pine Valley — Owner"

    @Test
    fun emptyConversationShowsPromptAndDisablesSendUntilTyped() {
        val controller = MessageController(FakeMessageDB())

        composeRule.setContent {
            MaterialTheme {
                MessageScreen(
                    reservationId = "res-101",
                    currentUserId = "entrant-1",
                    recipientId = "owner-1",
                    headerTitle = title,
                    messageController = controller
                )
            }
        }

        composeRule.onNodeWithText(title).assertIsDisplayed()
        composeRule.onNodeWithText("No messages yet. Send a message below to start the conversation.").assertIsDisplayed()
        composeRule.onNodeWithText("Send").assertIsNotEnabled()
    }

    @Test
    fun displaysExistingMessagesAndSendsNewMessage() {
        val fakeDB = FakeMessageDB(
            listOf(
                Message(
                    id = "m1",
                    senderId = "owner-1",
                    recipientId = "entrant-1",
                    reservationId = "res-101",
                    content = "Welcome! Gate code is 4812.",
                    timestamp = Date(1_780_000_000_000L)
                )
            )
        )
        val controller = MessageController(fakeDB)

        composeRule.setContent {
            MaterialTheme {
                MessageScreen(
                    reservationId = "res-101",
                    currentUserId = "entrant-1",
                    recipientId = "owner-1",
                    headerTitle = title,
                    messageController = controller
                )
            }
        }

        // The owner's message shows as an orange bubble
        composeRule.onNodeWithText("Welcome! Gate code is 4812.").assertIsDisplayed()

        composeRule.onNodeWithText("Message $title").performTextInput("Thanks, see you Friday!")
        composeRule.onNodeWithText("Send").assertIsEnabled().performClick()

        composeRule.onNodeWithText("Message sent.").assertIsDisplayed()
        composeRule.onNodeWithText("Thanks, see you Friday!").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(2, fakeDB.messages.size) }
    }

    @Test
    fun blankReservationIdShowsError() {
        val controller = MessageController(FakeMessageDB())

        composeRule.setContent {
            MaterialTheme {
                MessageScreen(
                    reservationId = "",
                    currentUserId = "entrant-1",
                    recipientId = "owner-1",
                    messageController = controller
                )
            }
        }

        composeRule.onNodeWithText("Missing reservation ID.").assertIsDisplayed()
    }
}
