package com.example.campsitelotterysystem

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.LotteryDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.User
import com.example.campsitelotterysystem.ui.AdminDashboardActivity
import com.example.campsitelotterysystem.ui.CampsiteDetailsScreen
import com.example.campsitelotterysystem.ui.CampsiteSearchScreen
import com.example.campsitelotterysystem.ui.OwnerDashboardActivity
import com.example.campsitelotterysystem.ui.ProfileScreen
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme
import com.example.campsitelotterysystem.ui.PolicyScreen
import com.example.campsitelotterysystem.ui.WelcomeScreen
import android.widget.Toast

/** Which screen is showing. Waitlists and Bookings are not built yet. */
private enum class AppScreen { WELCOME, POLICY, SEARCH, PROFILE, WIN }
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Get the current device ID
        val deviceId = getCurrentUserId(this)

        // Create the campsite controller
        val campsiteController = CampsiteController(FirestoreCampsiteDB())

        enableEdgeToEdge()

        setContent {
            var currentUser by remember { mutableStateOf<com.example.campsitelotterysystem.model.User?>(null) }
            
            androidx.compose.runtime.LaunchedEffect(deviceId) {
                FirestoreUserDB().getOrCreateUser(
                    deviceId,
                    onSuccess = { user ->
                        Log.d("UserDB", "Loaded user: $user")
                        currentUser = user
                    },
                    onFailure = { error ->
                        Log.e("UserDB", "Failed to load user", error)
                    }
                )
            }

            CampsiteLotterySystemTheme {
//                var screen by rememberSaveable { mutableStateOf(AppScreen.SEARCH) }
                var screen by rememberSaveable { mutableStateOf(AppScreen.WELCOME) }
                // Campsite isn't saveable, so this resets to search after a rotation.
                var selectedCampsite by remember { mutableStateOf<Campsite?>(null) }
                var winLottery by remember { mutableStateOf<com.example.campsitelotterysystem.model.Lottery?>(null) }
                var finishedReservation by remember { mutableStateOf<com.example.campsitelotterysystem.model.Reservation?>(null) }

                when (screen) {
                    AppScreen.WELCOME -> {
                        WelcomeScreen(
                            onSelectEntrant = { user ->
                                currentUser = user
                                selectedCampsite = null
                                screen = AppScreen.SEARCH
                            },
                            onSelectOwner = { user ->
                                currentUser = user
                                startActivity(Intent(this@MainActivity, OwnerDashboardActivity::class.java))
                            },
                            onSelectAdmin = { user ->
                                currentUser = user
                                startActivity(Intent(this@MainActivity, AdminDashboardActivity::class.java))
                            },
                            onOpenPolicy = {
                                screen = AppScreen.POLICY
                            }
                        )
                    }

                    AppScreen.POLICY -> {
                        PolicyScreen(
                            onBack = { screen = AppScreen.WELCOME }
                        )
                    }

                    AppScreen.SEARCH -> {
                        val campsite = selectedCampsite
                        if (campsite == null) {
                            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                                CampsiteSearchScreen(
                                    controller = campsiteController,
                                    onCampsiteClick = { selectedCampsite = it },
                                    onOpenProfile = { screen = AppScreen.PROFILE },
                                    onOpenWaitlists = {
                                        // Opens the win screen for a lottery this device won. Owen A.'s waitlists screen should replace this.
                                        FirestoreLotteryDB().getLotteriesWithUserInWaitlist(deviceId, onSuccess = { list ->
                                            val won = list.firstOrNull { deviceId in it.winners }
                                            if (won != null) {
                                                winLottery = won
                                                screen = AppScreen.WIN
                                            } else {
                                                Toast.makeText(this@MainActivity, "You have no lottery wins yet.", Toast.LENGTH_SHORT).show()
                                            }
                                        }, onFailure = {
                                            Log.e("Win", "Could not load lotteries", it)
                                            Toast.makeText(this@MainActivity, "Could not load your waitlists.", Toast.LENGTH_SHORT).show()
                                        })
                                    }
                                )

                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .statusBarsPadding()
                                        .padding(top = 100.dp, end = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExtendedFloatingActionButton(
                                        onClick = { startActivity(Intent(this@MainActivity, AdminDashboardActivity::class.java)) }
                                    ) { Text("Admin Dashboard") }

                                    ExtendedFloatingActionButton(
                                        onClick = { startActivity(Intent(this@MainActivity, OwnerDashboardActivity::class.java)) }
                                    ) { Text("Owner") }

                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            val db = com.example.campsitelotterysystem.db.DBConnector.db
                                            
                                            val randomNum = (1000..9999).random()
                                            val testLotteryId = "test-lottery-$randomNum"
                                            val testCampsiteId = "test-campsite-$randomNum"

                                            val now = java.util.Date()
                                            val nextWeek = java.util.Date(now.time + 7L * 86400000L)
                                            val yesterday = java.util.Date(now.time - 86400000L)
                                            val availableDates = listOf(
                                                java.util.Date(now.time + 86400000L * 4), 
                                                java.util.Date(now.time + 86400000L * 5), 
                                                java.util.Date(now.time + 86400000L * 6),
                                                java.util.Date(now.time + 86400000L * 7)
                                            )
                                            
                                            val campsite = com.example.campsitelotterysystem.model.Campsite(
                                                id = testCampsiteId,
                                                name = "Luxury Lakeside Cabin ($randomNum)",
                                                location = "Banff National Park",
                                                pricePerNight = 250.0,
                                                maximumOccupancy = 8,
                                                description = "A beautiful cabin by the lake, perfect for a relaxing getaway.",
                                                availableDates = availableDates,
                                                published = true
                                            )
                                            db.collection("campsites").document(testCampsiteId).set(campsite)

                                            val lottery = com.example.campsitelotterysystem.model.Lottery(
                                                id = testLotteryId,
                                                campsiteIds = listOf(testCampsiteId),
                                                registrationStartDate = yesterday,
                                                registrationEndDate = yesterday,
                                                bookingStartDate = now,
                                                bookingEndDate = nextWeek,
                                                numberOfWinners = 1,
                                                waitlistCapacity = 5,
                                                waitingList = listOf(deviceId),
                                                winners = listOf(deviceId),
                                                status = "drawn"
                                            )
                                            db.collection("lotteries").document(testLotteryId).set(lottery)
                                                .addOnSuccessListener {
                                                    Toast.makeText(this@MainActivity, "Test data added. Click waitlists (star icon) to view your win.", Toast.LENGTH_LONG).show()
                                                }
                                        }
                                    ) { Text("Add Booking Test") }

                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            val db = com.example.campsitelotterysystem.db.DBConnector.db
                                            db.collection("campsites").document("test-campsite-123").delete()
                                            db.collection("lotteries").document("test-lottery-456").delete()
                                            Toast.makeText(this@MainActivity, "Test data deleted.", Toast.LENGTH_SHORT).show()
                                        }
                                    ) { Text("Del Booking Test") }
                                }
                            }
                        }else {
                            CampsiteDetailsScreen(
                                campsite = campsite,
                                userId = deviceId,
                                onBack = { selectedCampsite = null },
                                isAdmin = currentUser?.role == "admin",
                                // allows admin to remove campsite ratings
                                onDeleteReview = { review, onComplete, onError ->
                                    val db = com.example.campsitelotterysystem.db.DBConnector.db
                                    // delete the review from the Firestore collection
                                    db.collection("reviews").document(review.id).delete()
                                        .addOnSuccessListener {
                                            val newCount = if (campsite.ratingCount > 1) campsite.ratingCount - 1 else 0
                                            val newAvg = if (newCount > 0) ((campsite.averageRating * campsite.ratingCount) - review.rating) / newCount else 0.0
                                            val updatedCampsite = campsite.copy(
                                                averageRating = newAvg,
                                                ratingCount = newCount
                                            )
                                            campsiteController.updateCampsite(
                                                campsite = updatedCampsite,
                                                onSuccess = {
                                                    selectedCampsite = updatedCampsite
                                                    onComplete()
                                                },
                                                onInvalid = { onError("Invalid campsite data") },
                                                onFailure = { onError(it.message ?: "Failed to update rating") }
                                            )
                                        }
                                        .addOnFailureListener {
                                            onError(it.message ?: "Failed to delete review")
                                        }
                                },
                                onRateCampsite = { rating, text, onComplete, onError ->
                                    val db = com.example.campsitelotterysystem.db.DBConnector.db
                                    db.collection("reviews")
                                        .whereEqualTo("campsiteId", campsite.id)
                                        .whereEqualTo("reviewerId", deviceId)
                                        .get()
                                        .addOnSuccessListener { snapshot ->
                                            if (!snapshot.isEmpty) {
                                                onError("You have already reviewed this campsite.")
                                            } else {
                                                val newCount = campsite.ratingCount + 1
                                                val newAvg = ((campsite.averageRating * campsite.ratingCount) + rating) / newCount
                                                val updatedCampsite = campsite.copy(
                                                    averageRating = newAvg,
                                                    ratingCount = newCount
                                                )
                                                val review = com.example.campsitelotterysystem.model.Review(
                                                    campsiteId = campsite.id,
                                                    reviewerId = deviceId,
                                                    rating = rating,
                                                    text = text,
                                                    reviewerName = currentUser?.name?.takeIf { it.isNotBlank() } ?: "Anonymous",
                                                    reviewerProfileImageUrl = currentUser?.profileImageUrl ?: ""
                                                )
                                                db.collection("reviews")
                                                    .add(review)
                                                    .addOnSuccessListener {
                                                        campsiteController.updateCampsite(
                                                            campsite = updatedCampsite,
                                                            onSuccess = {
                                                                selectedCampsite = updatedCampsite
                                                                onComplete()
                                                            },
                                                            onInvalid = { onError("Invalid campsite data") },
                                                            onFailure = { onError(it.message ?: "Failed to update") }
                                                        )
                                                    }
                                                    .addOnFailureListener {
                                                        onError(it.message ?: "Failed to save review")
                                                    }
                                            }
                                        }
                                        .addOnFailureListener {
                                            onError(it.message ?: "Failed to check existing reviews")
                                        }
                                }
                            )
                        }
                    }

                    AppScreen.PROFILE -> {
                        BackHandler {
                            selectedCampsite = null
                            screen = AppScreen.SEARCH
                        }
                        ProfileScreen(
                            onOpenSearch = {
                                selectedCampsite = null
                                screen = AppScreen.SEARCH
                            },
                            onDeleted = {
                                selectedCampsite = null
                                screen = AppScreen.WELCOME
                            }
                        )
                    }
                    AppScreen.WIN -> {
                        BackHandler { winLottery = null; screen = AppScreen.SEARCH }
                        winLottery?.let {
                            com.example.campsitelotterysystem.ui.LotteryWinScreen(
                                lottery = it,
                                onBack = { winLottery = null; screen = AppScreen.SEARCH },
                                onReserved = { res -> 
                                    winLottery = null
                                    finishedReservation = res
                                },
                                onDeclined = { winLottery = null; screen = AppScreen.SEARCH }
                            )
                        }
                        finishedReservation?.let { res ->
                            com.example.campsitelotterysystem.ui.ReservationConfirmationDialog(
                                reservation = res,
                                onDone = {
                                    finishedReservation = null
                                    screen = AppScreen.SEARCH
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
