package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.campsitelotterysystem.controller.MessageController
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.MessageDB
import com.example.campsitelotterysystem.db.NotificationDB
import com.example.campsitelotterysystem.model.Message
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.ui.AdminLogsScreen
import org.junit.Rule
import org.junit.Test
import java.util.Date

/**
 * Purpose : UI tests for AdminLogsScreen (US 03.08.01 Notification Logs & US 03.12.01 Message Logs).
 * Role : Verifies displaying, filtering, empty/error states for notification logs, and switching
 *        to the Message Logs tab to inspect message logs and details.
 * Outstanding issues : none
 * Updated for the restyled "Audit & Logs" screen (Notification Logs | Message Logs tabs, search box,
 * cards with a type chip, details dialog as label/value rows), with help from AI - Claude - 2026-11-30.
 */
class AdminLogsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeNotificationDB(
        private val logs: List<Notification> = emptyList(),
        private val failLoad: Boolean = false
    ) : NotificationDB {
        override fun saveIncomingNotification(
            recipientId: String,
            notification: Notification,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess()

        override fun saveOutgoingNotification(
            senderId: String,
            notification: Notification,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess()

        override fun logNotification(
            notification: Notification,
            onSuccess: () -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess()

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
        ) {
            if (failLoad) {
                onFailure(Exception("Simulated notification log failure"))
            } else {
                onSuccess(logs)
            }
        }
    }

    private class FakeMessageDB(private val logs: List<Message> = emptyList()) : MessageDB {
        override fun sendMessage(
            message: Message,
            onSuccess: (String) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess("id")

        override fun getMessagesForReservation(
            reservationId: String,
            onSuccess: (List<Message>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(emptyList())

        override fun getAllMessageLogs(
            onSuccess: (List<Message>) -> Unit,
            onFailure: (Exception) -> Unit
        ) = onSuccess(logs)
    }

    /** The logs are in a scrolling list under the tabs and search box. */
    private fun scrollTo(text: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun notificationsTabDisplaysLogsAndFiltersByQuery() {
        val sampleNotifications = listOf(
            Notification(
                id = "notif-1",
                timestamp = Date(1_780_000_000_000L),
                senderId = "owner-banff",
                recipientIds = listOf("user-101", "user-102"),
                messageContent = "Congrats! You won the Pine Lake lottery.",
                type = "won",
                lotteryId = "lotto-1"
            ),
            Notification(
                id = "notif-2",
                timestamp = Date(1_780_050_000_000L),
                senderId = "system",
                recipientIds = listOf("user-205"),
                messageContent = "Your campsite reservation was cancelled.",
                type = "cancellation",
                lotteryId = "lotto-2"
            )
        )

        composeRule.setContent {
            MaterialTheme {
                AdminLogsScreen(
                    controller = NotificationController(FakeNotificationDB(sampleNotifications)),
                    messageController = MessageController(FakeMessageDB())
                )
            }
        }

        // Notification Logs tab is selected by default
        composeRule.onNodeWithText("Audit & Logs").assertIsDisplayed()

        scrollTo("Congrats! You won the Pine Lake lottery.")
        composeRule.onNodeWithText("Congrats! You won the Pine Lake lottery.").assertIsDisplayed()
        composeRule.onNodeWithText("Won").assertIsDisplayed()
        composeRule.onNodeWithText("owner-banff").assertIsDisplayed()
        composeRule.onNodeWithText("Sent to 2 recipient(s)").assertIsDisplayed()
        composeRule.onNodeWithText("user-101, user-102").assertIsDisplayed()

        scrollTo("Your campsite reservation was cancelled.")
        composeRule.onNodeWithText("Your campsite reservation was cancelled.").assertIsDisplayed()
        composeRule.onNodeWithText("Cancellation").assertIsDisplayed()
        composeRule.onNodeWithText("system").assertIsDisplayed()

        // Search by sender / recipient / content / type
        composeRule.onNodeWithText("Search notifications").performTextInput("owner-banff")

        scrollTo("Congrats! You won the Pine Lake lottery.")
        composeRule.onNodeWithText("Congrats! You won the Pine Lake lottery.").assertIsDisplayed()
        composeRule.onNodeWithText("Your campsite reservation was cancelled.").assertDoesNotExist()

        // Search term with no matches shows empty filter state
        composeRule.onNodeWithText("Search notifications").performTextClearance()
        composeRule.onNodeWithText("Search notifications").performTextInput("nonexistent-user")

        composeRule.onNodeWithText("No notifications match your view.").assertIsDisplayed()
    }

    @Test
    fun emptyNotificationLogsShowsEmptyStateMessage() {
        composeRule.setContent {
            MaterialTheme {
                AdminLogsScreen(
                    controller = NotificationController(FakeNotificationDB(emptyList())),
                    messageController = MessageController(FakeMessageDB())
                )
            }
        }

        composeRule.onNodeWithText("No notifications match your view.").assertIsDisplayed()
    }

    @Test
    fun failedNotificationLoadShowsErrorMessage() {
        composeRule.setContent {
            MaterialTheme {
                AdminLogsScreen(
                    controller = NotificationController(FakeNotificationDB(failLoad = true)),
                    messageController = MessageController(FakeMessageDB())
                )
            }
        }

        composeRule.onNodeWithText("Simulated notification log failure").assertIsDisplayed()
    }

    @Test
    fun messagesTabDisplaysLogsFiltersAndOpensDetailsDialog() {
        val sampleMessages = listOf(
            Message(
                id = "msg-101",
                senderId = "owner-banff",
                recipientId = "entrant-avery",
                reservationId = "res-555",
                content = "Bear locker key is at the ranger station.",
                timestamp = Date(1_780_000_000_000L)
            ),
            Message(
                id = "msg-102",
                senderId = "owner-jasper",
                recipientId = "entrant-maya",
                reservationId = "res-777",
                content = "Campfire ban lifted for this weekend.",
                timestamp = Date(1_780_050_000_000L)
            )
        )

        composeRule.setContent {
            MaterialTheme {
                AdminLogsScreen(
                    controller = NotificationController(FakeNotificationDB()),
                    messageController = MessageController(FakeMessageDB(sampleMessages))
                )
            }
        }

        // Switch from Notification Logs to Message Logs
        composeRule.onNodeWithText("Message Logs").performClick()

        scrollTo("Reservation res-555")
        composeRule.onNodeWithText("Reservation res-555").assertIsDisplayed()
        composeRule.onNodeWithText("Bear locker key is at the ranger station.").assertIsDisplayed()
        scrollTo("Reservation res-777")
        composeRule.onNodeWithText("Reservation res-777").assertIsDisplayed()

        // Filter by reservation ID
        composeRule.onNodeWithText("Search messages").performTextInput("res-555")
        scrollTo("Reservation res-555")
        composeRule.onNodeWithText("Reservation res-555").assertIsDisplayed()
        composeRule.onNodeWithText("Reservation res-777").assertDoesNotExist()

        // Tap card to inspect full audit details dialog (each detail is a label and a value;
        // "Sender ID" / "Recipient ID" are also the filter box labels, so only their values are checked)
        composeRule.onNodeWithText("Bear locker key is at the ranger station.").performClick()
        composeRule.onNodeWithText("Message Details").assertIsDisplayed()
        composeRule.onNodeWithText("Message ID").assertIsDisplayed()
        composeRule.onNodeWithText("msg-101").assertIsDisplayed()
        composeRule.onNodeWithText("owner-banff").assertIsDisplayed()
        composeRule.onNodeWithText("entrant-avery").assertIsDisplayed()

        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Message Details").assertDoesNotExist()
    }

    @Test
    fun emptyMessageLogsShowsEmptyStateMessage() {
        composeRule.setContent {
            MaterialTheme {
                AdminLogsScreen(
                    controller = NotificationController(FakeNotificationDB()),
                    messageController = MessageController(FakeMessageDB(emptyList()))
                )
            }
        }

        composeRule.onNodeWithText("Message Logs").performClick()
        composeRule.onNodeWithText("No messages have been logged yet.").assertIsDisplayed()
    }
}
