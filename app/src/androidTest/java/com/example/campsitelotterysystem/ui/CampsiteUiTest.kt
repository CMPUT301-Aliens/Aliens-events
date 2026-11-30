
package com.example.campsitelotterysystem.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.CampsiteDB
import com.example.campsitelotterysystem.model.Campsite
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst

/**
 * Purpose : UI tests for the campsite search and details screens.
 * Updated for the restyled screens (orange header, Filters card above the results,
 * details split into page 1 and "Lottery & Reviews" page 2), with help from AI - Claude - 2026-11-30.
 */
@RunWith(AndroidJUnit4::class)
class CampsiteUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val pineLake = Campsite(
        id = "1",
        name = "Pine Lake Campground",
        location = "Edmonton",
        description = "A quiet campsite near the lake.",
        maximumOccupancy = 6,
        pricePerNight = 45.0,
        averageRating = 4.5,
        tags = listOf("lake", "fishing"),
        rulesAndPolicy = "No littering."
    )

    private val riverCamp = Campsite(
        id = "2",
        name = "River Camp",
        location = "Calgary",
        description = "A campsite beside the river.",
        maximumOccupancy = 4,
        pricePerNight = 35.0,
        averageRating = 4.0,
        tags = listOf("river")
    )

    private fun createController(): CampsiteController {
        return CampsiteController(
            FakeCampsiteDB(listOf(pineLake, riverCamp))
        )
    }

    /** The results list sits below the Filters card, so scroll the list until [text] is on screen. */
    private fun scrollResultsTo(text: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    private fun showSearch(onCampsiteClick: (Campsite) -> Unit = {}) {
        composeRule.setContent {
            MaterialTheme {
                CampsiteSearchScreen(
                    controller = createController(),
                    onCampsiteClick = onCampsiteClick
                )
            }
        }
    }

    private fun showDetails(
        onBack: () -> Unit = {},
        onRateCampsite: (Int, String, () -> Unit, (String) -> Unit) -> Unit = { _, _, _, _ -> }
    ) {
        composeRule.setContent {
            MaterialTheme {
                CampsiteDetailsScreen(
                    campsite = pineLake,
                    userId = "test-user",
                    onBack = onBack,
                    onRateCampsite = onRateCampsite
                )
            }
        }
    }

    /** The rating form is on page 2 ("Next: Lottery & Reviews"). */
    private fun openReviewsPage() {
        composeRule.onNodeWithText("Next: Lottery & Reviews", substring = true).performScrollTo().performClick()
        composeRule.onNodeWithText("Leave a Rating").performScrollTo()
    }

    @Test
    fun searchScreenDisplaysCampsites() {
        showSearch()

        composeRule.onNodeWithText("Search Campsites").assertIsDisplayed()

        scrollResultsTo("2 campsites found")
        composeRule.onNodeWithText("2 campsites found").assertIsDisplayed()

        scrollResultsTo("Pine Lake Campground")
        composeRule.onNodeWithText("Pine Lake Campground").assertIsDisplayed()

        scrollResultsTo("River Camp")
        composeRule.onNodeWithText("River Camp").assertIsDisplayed()
    }

    @Test
    fun searchScreenFiltersCampsitesByKeyword() {
        showSearch()

        composeRule.onNodeWithText("Enter campsite name, place or tag")
            .performTextInput("Pine")

        scrollResultsTo("1 campsites found")
        composeRule.onNodeWithText("1 campsites found").assertIsDisplayed()

        scrollResultsTo("Pine Lake Campground")
        composeRule.onNodeWithText("Pine Lake Campground").assertIsDisplayed()
    }

    @Test
    fun searchScreenOpensSelectedCampsite() {
        var selectedCampsite: Campsite? = null
        showSearch(onCampsiteClick = { selectedCampsite = it })

        scrollResultsTo("Pine Lake Campground")
        composeRule.onNodeWithText("Pine Lake Campground").performClick()

        composeRule.runOnIdle {
            assertEquals("1", selectedCampsite?.id)
        }
    }

    @Test
    fun  detailsScreenDisplaysCampsiteInformation() {
        showDetails()

        // Name, price and guests are in the orange header
        composeRule.onNodeWithText("Pine Lake Campground").assertIsDisplayed()
        composeRule.onNodeWithText("Up to 6 guests", substring = true).assertIsDisplayed()

        composeRule.onNodeWithText("About this campsite").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("A quiet campsite near the lake.").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Edmonton").onFirst().performScrollTo().assertIsDisplayed()

        // Tags are shown as amenity chips
        composeRule.onNodeWithText("Amenities").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("lake").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("fishing").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Rules and Policies").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No littering.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun detailsScreenBackButtonCallsOnBack() {
        var backClicked = false
        showDetails(onBack = { backClicked = true })

        composeRule.onNodeWithContentDescription("Go back").performClick()

        composeRule.runOnIdle {
            assertEquals(true, backClicked)
        }
    }

    @Test
    fun detailsScreenRatingFormSubmits() {
        var ratingSubmitted = 0
        var textSubmitted = ""
        showDetails(onRateCampsite = { rating, text, onComplete, _ ->
            ratingSubmitted = rating
            textSubmitted = text
            onComplete()
        })

        openReviewsPage()
        composeRule.onNodeWithText("Leave a Rating").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("4 Star").performScrollTo().performClick()
        composeRule.onNodeWithText("Add a comment (optional)").performScrollTo().performTextInput("Great view!")
        composeRule.onNodeWithText("Submit Rating").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(4, ratingSubmitted)
            assertEquals("Great view!", textSubmitted)
        }
    }

    @Test
    fun detailsScreenRatingFormShowsErrorOnZeroStars() {
        showDetails()

        openReviewsPage()
        composeRule.onNodeWithText("Submit Rating").performScrollTo().performClick()

        composeRule.onNodeWithText("Error: Please select a star rating.").performScrollTo().assertIsDisplayed()
    }
}

/**
 * In-memory database for campsite UI tests.
 * Prevents tests from connecting to Firebase.
 */
private class FakeCampsiteDB(
    private val data: List<Campsite>
) : CampsiteDB {

    override fun addCampsite(
        campsite: Campsite,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess(campsite.id)
    }

    override fun removeCampsite(
        campsite: Campsite,
        onSuccess: (String) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess(campsite.id)
    }

    override fun updateCampsite(
        campsite: Campsite,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess()
    }

    override fun getCampsite(
        id: String,
        onSuccess: (Campsite?) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess(data.find { it.id == id })
    }

    override fun getCampsitesByOwner(
        ownerId: String,
        onSuccess: (List<Campsite>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess(data.filter { it.ownerId == ownerId })
    }

    override fun getAllCampsites(
        onSuccess: (List<Campsite>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess(data)
    }

    override fun removeAllCampsitesByOwner(
        ownerId: String,
        onSuccess: () -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        onSuccess()
    }
}
