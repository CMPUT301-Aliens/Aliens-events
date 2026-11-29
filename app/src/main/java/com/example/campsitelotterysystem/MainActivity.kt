package com.example.campsitelotterysystem

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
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
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.ui.ActiveReservationsScreen
import com.example.campsitelotterysystem.ui.AdminDashboardActivity
import com.example.campsitelotterysystem.ui.CampsiteDetailsScreen
import com.example.campsitelotterysystem.ui.CampsiteSearchScreen
import com.example.campsitelotterysystem.ui.OwnerDashboardActivity
import com.example.campsitelotterysystem.ui.ProfileScreen
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme

private enum class AppScreen {
    SEARCH, PROFILE, WIN, BOOKINGS
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val deviceId = getCurrentUserId(this)

        val campsiteController =
            CampsiteController(FirestoreCampsiteDB())

        enableEdgeToEdge()

        setContent {

            var currentUser by remember {
                mutableStateOf<com.example.campsitelotterysystem.model.User?>(null)
            }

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

                var screen by rememberSaveable {
                    mutableStateOf(AppScreen.SEARCH)
                }

                var selectedCampsite by remember {
                    mutableStateOf<Campsite?>(null)
                }

                var winLottery by remember {
                    mutableStateOf<com.example.campsitelotterysystem.model.Lottery?>(null)
                }

                when (screen) {

                    AppScreen.SEARCH -> {

                        val campsite = selectedCampsite

                        if (campsite == null) {

                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                            ) {

                                CampsiteSearchScreen(
                                    controller = campsiteController,

                                    onCampsiteClick = {
                                        selectedCampsite = it
                                    },

                                    onOpenProfile = {
                                        screen = AppScreen.PROFILE
                                    },

                                    onOpenWaitlists = {

                                        FirestoreLotteryDB()
                                            .getLotteriesWithUserInWaitlist(
                                                deviceId,

                                                onSuccess = { list ->

                                                    val won = list.firstOrNull {
                                                        deviceId in it.winners
                                                    }

                                                    if (won != null) {
                                                        winLottery = won
                                                        screen = AppScreen.WIN
                                                    } else {
                                                        Toast.makeText(
                                                            this@MainActivity,
                                                            "You have no lottery wins yet.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },

                                                onFailure = {
                                                    Log.e(
                                                        "Win",
                                                        "Could not load lotteries",
                                                        it
                                                    )

                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "Could not load your waitlists.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            )
                                    },

                                    // OPEN ACTIVE RESERVATIONS
                                    onOpenBookings = {
                                        screen = AppScreen.BOOKINGS
                                    }
                                )

                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .navigationBarsPadding()
                                        .padding(16.dp),

                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {

                                    // Temporary buttons for testing.
                                    ExtendedFloatingActionButton(
                                        onClick = {

                                            val intent = Intent(
                                                this@MainActivity,
                                                com.example.campsitelotterysystem.ui.MessageActivity::class.java
                                            ).apply {

                                                putExtra(
                                                    com.example.campsitelotterysystem.ui.MessageActivity.EXTRA_RESERVATION_ID,
                                                    "test-res-101"
                                                )

                                                putExtra(
                                                    com.example.campsitelotterysystem.ui.MessageActivity.EXTRA_RECIPIENT_ID,
                                                    "test-owner-999"
                                                )

                                                putExtra(
                                                    com.example.campsitelotterysystem.ui.MessageActivity.EXTRA_HEADER_TITLE,
                                                    "Pine Valley — Owner"
                                                )
                                            }

                                            startActivity(intent)
                                        }
                                    ) {
                                        Text("Test Chat")
                                    }

                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            startActivity(
                                                Intent(
                                                    this@MainActivity,
                                                    AdminDashboardActivity::class.java
                                                )
                                            )
                                        }
                                    ) {
                                        Text("Admin Dashboard")
                                    }

                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            startActivity(
                                                Intent(
                                                    this@MainActivity,
                                                    OwnerDashboardActivity::class.java
                                                )
                                            )
                                        }
                                    ) {
                                        Text("Owner")
                                    }
                                }
                            }

                        } else {

                            CampsiteDetailsScreen(
                                campsite = campsite,
                                userId = deviceId,

                                onBack = {
                                    selectedCampsite = null
                                },

                                isAdmin = currentUser?.role == "admin",

                                onDeleteReview = {
                                        review, onComplete, onError ->

                                    val db =
                                        com.example.campsitelotterysystem.db.DBConnector.db

                                    db.collection("reviews")
                                        .document(review.id)
                                        .delete()

                                        .addOnSuccessListener {

                                            val newCount =
                                                if (campsite.ratingCount > 1) {
                                                    campsite.ratingCount - 1
                                                } else {
                                                    0
                                                }

                                            val newAvg =
                                                if (newCount > 0) {
                                                    (
                                                            (campsite.averageRating *
                                                                    campsite.ratingCount) -
                                                                    review.rating
                                                            ) / newCount
                                                } else {
                                                    0.0
                                                }

                                            val updatedCampsite =
                                                campsite.copy(
                                                    averageRating = newAvg,
                                                    ratingCount = newCount
                                                )

                                            campsiteController.updateCampsite(
                                                campsite = updatedCampsite,

                                                onSuccess = {
                                                    selectedCampsite =
                                                        updatedCampsite
                                                    onComplete()
                                                },

                                                onInvalid = {
                                                    onError("Invalid campsite data")
                                                },

                                                onFailure = {
                                                    onError(
                                                        it.message
                                                            ?: "Failed to update rating"
                                                    )
                                                }
                                            )
                                        }

                                        .addOnFailureListener {
                                            onError(
                                                it.message
                                                    ?: "Failed to delete review"
                                            )
                                        }
                                },

                                onRateCampsite = {
                                        rating, text, onComplete, onError ->

                                    val db =
                                        com.example.campsitelotterysystem.db.DBConnector.db

                                    db.collection("reviews")
                                        .whereEqualTo("campsiteId", campsite.id)
                                        .whereEqualTo("reviewerId", deviceId)
                                        .get()

                                        .addOnSuccessListener { snapshot ->

                                            if (!snapshot.isEmpty) {

                                                onError(
                                                    "You have already reviewed this campsite."
                                                )

                                            } else {

                                                val newCount =
                                                    campsite.ratingCount + 1

                                                val newAvg =
                                                    (
                                                            (campsite.averageRating *
                                                                    campsite.ratingCount) +
                                                                    rating
                                                            ) / newCount

                                                val updatedCampsite =
                                                    campsite.copy(
                                                        averageRating = newAvg,
                                                        ratingCount = newCount
                                                    )

                                                val review =
                                                    com.example.campsitelotterysystem.model.Review(
                                                        campsiteId = campsite.id,
                                                        reviewerId = deviceId,
                                                        rating = rating,
                                                        text = text,
                                                        reviewerName =
                                                            currentUser?.name
                                                                ?.takeIf {
                                                                    it.isNotBlank()
                                                                }
                                                                ?: "Anonymous",
                                                        reviewerProfileImageUrl =
                                                            currentUser?.profileImageUrl ?: ""
                                                    )

                                                db.collection("reviews")
                                                    .add(review)

                                                    .addOnSuccessListener {

                                                        campsiteController.updateCampsite(
                                                            campsite = updatedCampsite,

                                                            onSuccess = {
                                                                selectedCampsite =
                                                                    updatedCampsite
                                                                onComplete()
                                                            },

                                                            onInvalid = {
                                                                onError(
                                                                    "Invalid campsite data"
                                                                )
                                                            },

                                                            onFailure = {
                                                                onError(
                                                                    it.message
                                                                        ?: "Failed to update"
                                                                )
                                                            }
                                                        )
                                                    }

                                                    .addOnFailureListener {
                                                        onError(
                                                            it.message
                                                                ?: "Failed to save review"
                                                        )
                                                    }
                                            }
                                        }

                                        .addOnFailureListener {
                                            onError(
                                                it.message
                                                    ?: "Failed to check existing reviews"
                                            )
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
                            }
                        )
                    }

                    AppScreen.WIN -> {

                        BackHandler {
                            winLottery = null
                            screen = AppScreen.SEARCH
                        }

                        winLottery?.let {

                            com.example.campsitelotterysystem.ui.LotteryWinScreen(
                                lottery = it,

                                onBack = {
                                    winLottery = null
                                    screen = AppScreen.SEARCH
                                },

                                onReserved = {
                                    winLottery = null
                                    screen = AppScreen.SEARCH
                                },

                                onDeclined = {
                                    winLottery = null
                                    screen = AppScreen.SEARCH
                                }
                            )
                        }
                    }

                    // ACTIVE RESERVATIONS SCREEN
                    AppScreen.BOOKINGS -> {

                        BackHandler {
                            screen = AppScreen.SEARCH
                        }

                        ActiveReservationsScreen(
                            userId = deviceId,

                            onBack = {
                                screen = AppScreen.SEARCH
                            }
                        )
                    }
                }
            }
        }
    }
}