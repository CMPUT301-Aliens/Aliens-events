package com.example.campsitelotterysystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.db.NotificationDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.ui.LotteryEditScreen
import com.example.campsitelotterysystem.ui.LotteryManagementScreen
import com.example.campsitelotterysystem.ui.ViewIncomingNotifications
import org.junit.Rule
import org.junit.Test
import java.util.Date

/**
 * UI test for the incoming notification screens (#59, #60).
 */
class IncomingNotificationsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private class DummyCampsiteDB : NotificationDB {


        val savedData = mutableListOf<Notification>(
            Notification("1a869606-e864-4bbb-940b-cf3ffc4c646e", Date(5000), "system",
                    listOf("c36824dca14fb01e"), "Congratulations on Lottery win!",
                "won", ""),
            Notification("72475d44-cfbf-4cdd-81d1-450fa49ef3ba", Date(6000), senderId = "3482a39f31a2e5bc",
            listOf("c36824dca14fb01e"), "You lost this lottery", "lost", "")
            )

        override fun saveIncomingNotification(recipientId: String, notification: Notification, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess()
        }
        override fun saveOutgoingNotification(senderId: String, notification: Notification, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess()
        }
        override fun logNotification(notification: Notification, onSuccess: () -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess()
        }

        override fun getIncomingNotifications(userId: String, onSuccess: (List<Notification>) -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess(savedData)
        }

        override fun getOutgoingNotifications(userId: String, onSuccess: (List<Notification>) -> Unit, onFailure: (Exception) -> Unit) {
            onSuccess(mutableListOf<Notification>())
        }

        override fun getAllNotificationLogs(onSuccess: (List<Notification>) -> Unit, onFailure: (Exception) -> Unit)  {
            onSuccess(mutableListOf<Notification>())
        }}

        @Test
        fun notificationsDisplayProperly() {
            composeRule.setContent { ViewIncomingNotifications("c36824dca14fb01e", onBack = {},
                NotificationController( DummyCampsiteDB())) }

            composeRule.onNodeWithText("Lottery Won").assertIsDisplayed()
            composeRule.onNodeWithText(Date(5000).toString()).assertIsDisplayed()
            composeRule.onNodeWithText("\nFrom: system").assertIsDisplayed()
            composeRule.onNodeWithText("\nCongratulations on Lottery win!").assertIsDisplayed()

            composeRule.onNodeWithText("Lottery Lost").assertIsDisplayed()
            composeRule.onNodeWithText(Date(6000).toString()).assertIsDisplayed()
            composeRule.onNodeWithText("\nFrom: 3482a39f31a2e5bc").assertIsDisplayed()
            composeRule.onNodeWithText("\nYou lost this lottery").assertIsDisplayed()


            }
        }













