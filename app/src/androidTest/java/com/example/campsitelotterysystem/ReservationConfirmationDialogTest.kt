package com.example.campsitelotterysystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.ui.ReservationConfirmationDialog
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Purpose : UI tests for ReservationConfirmationDialog (US 01.05.01).
 * Role : Verifies that Booking ID, campsite name and location, check-in/check-out dates, cost, and the "Done" button display and dismiss properly.
 * Outstanding issues : none
 * Updated for the restyled full-screen confirmation (Booking Details card, "Download Confirmation (CSV)"),
 * with help from AI - Claude - 2026-11-30.
 */

class ReservationConfirmationDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun confirmationDialogDisplaysAllDetailsAndClosesOnDone() {
        val checkIn = Date(1_780_000_000_000L)
        val checkOut = Date(1_780_172_800_000L)
        val fmt = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        var doneClicked = false

        val reservation = Reservation(
            id = "BOOK-98765",
            entrantId = "user-1",
            campsiteId = "camp-1",
            campsiteName = "Jasper Lakeview",
            campsiteLocation = "Jasper, AB",
            reservedDates = listOf(checkIn, checkOut),
            totalCost = 120.0
        )

        composeRule.setContent {
            MaterialTheme {
                ReservationConfirmationDialog(
                    reservation = reservation,
                    onDone = { doneClicked = true }
                )
            }
        }

        // Header
        composeRule.onNodeWithText("Reservation Confirmed!").assertIsDisplayed()
        composeRule.onNodeWithText("Booking Reference ID: BOOK-98765").assertIsDisplayed()

        // Booking Details card: each row is a label and a value
        composeRule.onNodeWithText("Jasper Lakeview").performScrollTo().assertIsDisplayed()
        // The location shows in the card and again on the map preview
        composeRule.onAllNodesWithText("Jasper, AB").onFirst().performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Check-in").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(fmt.format(checkIn)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Check-out").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(fmt.format(checkOut)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Total cost").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("$120.00").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Done").performScrollTo().performClick()
        composeRule.runOnIdle { assertTrue(doneClicked) }
    }

    @Test
    fun confirmationDialogDisplaysExportCsvButtonAndClicks() {
        val checkIn = Date(1_780_000_000_000L)
        val checkOut = Date(1_780_172_800_000L)

        val reservation = Reservation(
            id = "BOOK-CSV-123",
            entrantId = "user-1",
            campsiteId = "camp-1",
            campsiteName = "Export Test Camp",
            campsiteLocation = "Export City, AB",
            reservedDates = listOf(checkIn, checkOut),
            totalCost = 150.0
        )

        composeRule.setContent {
            MaterialTheme {
                ReservationConfirmationDialog(
                    reservation = reservation,
                    onDone = { }
                )
            }
        }

        // Verify the CSV download button is displayed
        composeRule.onNodeWithText("Download Confirmation (CSV)").performScrollTo().assertIsDisplayed()

        // Perform click to ensure no crashes occur during file generation logic
        composeRule.onNodeWithText("Download Confirmation (CSV)").performClick()

        // Wait for idle to allow coroutines (like Snackbar) to process
        composeRule.waitForIdle()
    }
}
