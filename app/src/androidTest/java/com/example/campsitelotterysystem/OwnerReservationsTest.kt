package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.ReservationCard
import com.example.campsitelotterysystem.ui.RulesConfirmationDialog
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Date

/**
 * Purpose : UI tests for the owner's ReservationCard and the RulesConfirmationDialog.
 * Updated for the restyled card ("Reject / Cancel Reservation" button), with help from AI - Claude - 2026-11-30.
 */
class OwnerReservationsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val day = 24L * 60 * 60 * 1000
    private val reservation = Reservation(
        id = "res-1", checkIn = Date(System.currentTimeMillis() + 10 * day),
        checkOut = Date(System.currentTimeMillis() + 13 * day), numberOfGuests = 3
    )

    @Test
    fun activeCardShowsGuestAndRejects() {
        var rejected = false
        composeRule.setContent {
            MaterialTheme { ReservationCard(reservation, "mike", true, onRejectClick = { rejected = true }, onMessageClick = {}) }
        }
        composeRule.onNodeWithText("mike").assertIsDisplayed()
        composeRule.onNodeWithText("Reject / Cancel Reservation").performClick()
        composeRule.runOnIdle { assertTrue(rejected) }
    }

    @Test
    fun pastCardHasNoRejectButton() {
        composeRule.setContent {
            MaterialTheme { ReservationCard(reservation.copy(status = "past"), "mike", false, onRejectClick = {}, onMessageClick = {}) }
        }
        composeRule.onNodeWithText("Completed").assertIsDisplayed()
        composeRule.onNodeWithText("Reject / Cancel Reservation").assertDoesNotExist()
    }

    @Test
    fun RulesConfirmOnlyAfterTicking() {
        var accepted = false
        composeRule.setContent {
            MaterialTheme { RulesConfirmationDialog("Pine Lake", "No fires after 10 pm.", onAccept = { accepted = true }, onCancel = {}) }
        }
        composeRule.onNodeWithText("Confirm").assertIsNotEnabled()
        composeRule.onNodeWithText("I have read and accept the rules").performClick()
        composeRule.onNodeWithText("Confirm").assertIsEnabled()
        composeRule.onNodeWithText("Confirm").performClick()
        composeRule.runOnIdle { assertTrue(accepted) }
    }
}
