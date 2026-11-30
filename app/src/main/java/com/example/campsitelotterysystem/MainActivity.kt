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
import com.example.campsitelotterysystem.ui.PolicyScreen
import com.example.campsitelotterysystem.ui.WelcomeScreen
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions

/** Which screen is showing. Waitlists are not built yet. */
private enum class AppScreen { WELCOME, POLICY, SEARCH, PROFILE, WIN, BOOKINGS }
class MainActivity : ComponentActivity() {

    private var screenState by mutableStateOf<AppScreen?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("START_AS_ENTRANT", false)) {
            screenState = AppScreen.SEARCH
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("START_AS_ENTRANT", false)) {
            screenState = AppScreen.SEARCH
        }

        // Get the current device ID
        val deviceId = getCurrentUserId(this)

        // Create the campsite controller
        val campsiteController = CampsiteController(FirestoreCampsiteDB())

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
                val defaultScreen = if (intent.getBooleanExtra("START_AS_ENTRANT", false)) AppScreen.SEARCH else AppScreen.WELCOME
                var screen by rememberSaveable { mutableStateOf(defaultScreen) }

                screenState?.let {
                    screen = it
                    screenState = null
                }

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
                                startActivity(Intent(this@MainActivity, com.example.campsitelotterysystem.ui.AdminMenuActivity::class.java))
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
                            BackHandler {
                                if (currentUser?.role == "admin") {
                                    screen = AppScreen.WELCOME
                                    startActivity(Intent(this@MainActivity, com.example.campsitelotterysystem.ui.AdminMenuActivity::class.java))
                                } else {
                                    screen = AppScreen.WELCOME
                                }
                            }

                            Box(Modifier.fillMaxSize().statusBarsPadding()) {
                                CampsiteSearchScreen(
                                    controller = campsiteController,

                                    onCampsiteClick = {
                                        selectedCampsite = it
                                    },

                                    onOpenProfile = {
                                        screen = AppScreen.PROFILE
                                    },

                                    onOpenWaitlists = {

                                        // Opens the win screen for a lottery this device won.
                                        FirestoreLotteryDB().getLotteriesWithUserInWaitlist(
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

                                // QR CODE SCANNER BUTTON
                                ExtendedFloatingActionButton(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(90.dp),

                                    onClick = {

                                        val scannerOptions =
                                            GmsBarcodeScannerOptions.Builder()
                                                .setBarcodeFormats(
                                                    Barcode.FORMAT_QR_CODE
                                                )
                                                .build()

                                        GmsBarcodeScanning
                                            .getClient(
                                                this@MainActivity,
                                                scannerOptions
                                            )
                                            .startScan()

                                            .addOnSuccessListener { barcode ->

                                                val qrValue =
                                                    barcode.rawValue?.trim()

                                                if (qrValue.isNullOrEmpty()) {

                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "QR code is empty.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()

                                                } else {

                                                    campsiteController.getAllCampsites(

                                                        onSuccess = { campsites ->

                                                            val matchedCampsite =
                                                                campsites.firstOrNull {
                                                                    it.id == qrValue ||
                                                                            it.qrCodeData == qrValue
                                                                }

                                                            if (matchedCampsite != null) {

                                                                selectedCampsite =
                                                                    matchedCampsite

                                                            } else {

                                                                Toast.makeText(
                                                                    this@MainActivity,
                                                                    "No campsite matches this QR code.",
                                                                    Toast.LENGTH_SHORT
                                                                ).show()
                                                            }
                                                        },

                                                        onFailure = { error ->

                                                            Log.e(
                                                                "QRScan",
                                                                "Could not load campsites",
                                                                error
                                                            )

                                                            Toast.makeText(
                                                                this@MainActivity,
                                                                "Could not load campsite details.",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    )
                                                }
                                            }

                                            .addOnCanceledListener {
                                                Log.d(
                                                    "QRScan",
                                                    "QR scanning was cancelled"
                                                )
                                            }

                                            .addOnFailureListener { error ->

                                                Log.e(
                                                    "QRScan",
                                                    "QR scanning failed",
                                                    error
                                                )

                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Unable to scan QR code.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                    }
                                ) {
                                    Text("Scan QR")
                                }

                                // EXISTING TEST BUTTONS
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

                                // Allows admin to remove campsite ratings.
                                onDeleteReview = { review, onComplete, onError ->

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
                            },
                            onDeleted = {
                                selectedCampsite = null
                                screen = AppScreen.WELCOME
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
