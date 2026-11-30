package com.example.campsitelotterysystem

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.db.DBConnector
import com.example.campsitelotterysystem.db.FirestoreCampsiteDB
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.Reservation
import com.example.campsitelotterysystem.model.Review
import com.example.campsitelotterysystem.model.User
import com.example.campsitelotterysystem.ui.ActiveWaitListActivity
import com.example.campsitelotterysystem.ui.AdminMenuActivity
import com.example.campsitelotterysystem.ui.CampsiteDetailsScreen
import com.example.campsitelotterysystem.ui.CampsiteSearchScreen
import com.example.campsitelotterysystem.ui.LotteryWinScreen
import com.example.campsitelotterysystem.ui.MyBookingsScreen
import com.example.campsitelotterysystem.ui.OwnerDashboardActivity
import com.example.campsitelotterysystem.ui.PolicyScreen
import com.example.campsitelotterysystem.ui.ProfileScreen
import com.example.campsitelotterysystem.ui.ReservationConfirmationDialog
import com.example.campsitelotterysystem.ui.ViewIncomingNotifications
import com.example.campsitelotterysystem.ui.WelcomeScreen
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/** Which entrant screen is showing. Owners and admins get their own activities. */
private enum class AppScreen { WELCOME, POLICY, SEARCH, PROFILE, WIN, BOOKINGS, WAITLISTS, NOTIFICATIONS }

/**
 * Purpose : App entry point. Shows the Welcome screen, then the entrant screens
 *           (search, campsite details, profile, lottery win, my bookings).
 * Role : Holds which screen is showing and wires each screen's buttons to the next one.
 *        Owners open OwnerDashboardActivity and admins open AdminMenuActivity. Opening this activity
 *        with START_AS_ENTRANT = true jumps straight to the entrant search screen.
 * Outstanding issues : "Waitlists" opens the win screen for the first won lottery until the
 *                      waitlists screen is built.
 */
class MainActivity : ComponentActivity() {

    /** Set when another screen reopens this activity with START_AS_ENTRANT (e.g. admin "Switch role"). */
    private var screenState by mutableStateOf<AppScreen?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_START_AS_ENTRANT, false)) {
            screenState = AppScreen.SEARCH
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent.getBooleanExtra(EXTRA_START_AS_ENTRANT, false)) {
            screenState = AppScreen.SEARCH
        }

        val deviceId = getCurrentUserId(this)
        val campsiteController = CampsiteController(FirestoreCampsiteDB())

        setContent {
            CampsiteLotterySystemTheme {
                var currentUser by remember { mutableStateOf<User?>(null) }
                val defaultScreen =
                    if (intent.getBooleanExtra(EXTRA_START_AS_ENTRANT, false)) AppScreen.SEARCH else AppScreen.WELCOME
                var screen by rememberSaveable { mutableStateOf(defaultScreen) }
                screenState?.let {
                    screen = it
                    screenState = null
                }
                // Campsite isn't saveable, so this resets to search after a rotation.
                var selectedCampsite by remember { mutableStateOf<Campsite?>(null) }
                var winLottery by remember { mutableStateOf<Lottery?>(null) }
                var confirmedReservation by remember { mutableStateOf<Reservation?>(null) }

                LaunchedEffect(deviceId) {
                    FirestoreUserDB().getOrCreateUser(
                        deviceId,
                        onSuccess = { user -> currentUser = user },
                        onFailure = { error -> Log.e("UserDB", "Failed to load user", error) }
                    )
                }

                fun goTo(next: AppScreen) {
                    selectedCampsite = null
                    screen = next
                }

                /** Opens the win screen for a lottery this device won (until the waitlists screen exists). */
                fun openWaitlists() {
                    FirestoreLotteryDB().getLotteriesWithUserInWaitlist(
                        deviceId,
                        onSuccess = { list ->
                            val won = list.firstOrNull { deviceId in it.winners }
                            if (won != null) {
                                winLottery = won
                                screen = AppScreen.WIN
                            } else {
                                toast("You have no lottery wins yet.")
                            }
                        },
                        onFailure = {
                            Log.e("Win", "Could not load lotteries", it)
                            toast("Could not load your waitlists.")
                        }
                    )
                }

                when (screen) {
                    AppScreen.WELCOME -> WelcomeScreen(
                        onSelectEntrant = { user ->
                            currentUser = user
                            goTo(AppScreen.SEARCH)
                        },
                        onSelectOwner = { user ->
                            currentUser = user
                            startActivity(Intent(this@MainActivity, OwnerDashboardActivity::class.java))
                        },
                        onSelectAdmin = { user ->
                            currentUser = user
                            startActivity(Intent(this@MainActivity, AdminMenuActivity::class.java))
                        },
                        onOpenPolicy = { screen = AppScreen.POLICY }
                    )

                    AppScreen.POLICY -> PolicyScreen(onBack = { screen = AppScreen.WELCOME })

                    AppScreen.SEARCH -> {
                        val campsite = selectedCampsite
                        if (campsite == null) {
                            BackHandler {
                                screen = AppScreen.WELCOME
                                // Admins who switched to entrant view go back to their admin menu.
                                if (currentUser?.role == "admin") {
                                    startActivity(Intent(this@MainActivity, AdminMenuActivity::class.java))
                                }
                            }
                            CampsiteSearchScreen(
                                controller = campsiteController,
                                onCampsiteClick = { selectedCampsite = it },
                                onOpenProfile = { goTo(AppScreen.PROFILE) },
                                onOpenWaitlists = {  goTo(AppScreen.WAITLISTS) },
                                onOpenBookings = { goTo(AppScreen.BOOKINGS) },
                                onOpenNotifications = {goTo(AppScreen.NOTIFICATIONS)},
                                onScanQr = { startQrScan(campsiteController) { found -> selectedCampsite = found } }
                            )
                        } else {
                            CampsiteDetailsScreen(
                                campsite = campsite,
                                userId = deviceId,
                                onBack = { selectedCampsite = null },
                                isAdmin = currentUser?.role == "admin",
                                // allows admin to remove campsite ratings
                                onDeleteReview = { review, onComplete, onError ->
                                    deleteReview(campsiteController, campsite, review,
                                        onUpdated = { updated -> selectedCampsite = updated; onComplete() },
                                        onError = onError)
                                },
                                onRateCampsite = { rating, text, onComplete, onError ->
                                    addReview(campsiteController, campsite, deviceId, currentUser, rating, text,
                                        onUpdated = { updated -> selectedCampsite = updated; onComplete() },
                                        onError = onError)
                                }
                            )
                        }
                    }

                    AppScreen.PROFILE -> {
                        BackHandler { goTo(AppScreen.SEARCH) }
                        ProfileScreen(
                            onOpenSearch = { goTo(AppScreen.SEARCH) },
                            onOpenWaitlists = { openWaitlists() },
                            onOpenBookings = { goTo(AppScreen.BOOKINGS) },
                            onDeleted = { goTo(AppScreen.WELCOME) }
                        )
                    }

                    AppScreen.WIN -> {
                        BackHandler { winLottery = null; goTo(AppScreen.SEARCH) }
                        winLottery?.let {
                            LotteryWinScreen(
                                lottery = it,
                                onBack = { winLottery = null; goTo(AppScreen.SEARCH) },
                                // #53: show the confirmation, then the booking appears under My Bookings.
                                onReserved = { reservation ->
                                    winLottery = null
                                    confirmedReservation = reservation
                                    goTo(AppScreen.BOOKINGS)
                                },
                                onDeclined = { winLottery = null; goTo(AppScreen.SEARCH) }
                            )
                        }
                    }

                    AppScreen.BOOKINGS -> {
                        BackHandler { goTo(AppScreen.SEARCH) }
                        MyBookingsScreen(
                            userId = deviceId,
                            onOpenSearch = { goTo(AppScreen.SEARCH) },
                            onOpenWaitlists = { goTo(AppScreen.WAITLISTS) },
                            onOpenProfile = { goTo(AppScreen.PROFILE) },
                            // Leave a Rating / Book Again open the campsite's details.
                            onOpenCampsite = { found ->
                                screen = AppScreen.SEARCH
                                selectedCampsite = found
                            }
                        )
                    }
                    AppScreen.WAITLISTS -> {
                        BackHandler { goTo(AppScreen.SEARCH) }
                        ActiveWaitListActivity(
                            userId = deviceId,
                            onOpenSearch = { goTo(AppScreen.SEARCH) },
                            onOpenProfile = { goTo(AppScreen.PROFILE) },
                        )
                    }
                    AppScreen.NOTIFICATIONS -> {
                            BackHandler { goTo(AppScreen.SEARCH) }
                        ViewIncomingNotifications(
                            userId = deviceId,
                            onBack = { goTo(AppScreen.SEARCH)}

                        )
                    }
                }

                confirmedReservation?.let { reservation ->
                    ReservationConfirmationDialog(reservation = reservation, onDone = { confirmedReservation = null })
                }
            }
        }
    }

    companion object {
        /** Intent extra other activities use to open the app straight on the entrant search screen. */
        const val EXTRA_START_AS_ENTRANT = "START_AS_ENTRANT"
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    /**
     * US 01.12.01: opens Google's QR scanner (no camera permission needed) and passes the matching,
     * published campsite to [onFound]. Codes can hold the campsite ID or its qrCodeData link.
     */
    private fun startQrScan(controller: CampsiteController, onFound: (Campsite) -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()

        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val qrValue = barcode.rawValue?.trim()
                if (qrValue.isNullOrEmpty()) {
                    toast("QR code is empty.")
                    return@addOnSuccessListener
                }
                controller.getAllCampsites(
                    onSuccess = { campsites ->
                        val match = campsites.firstOrNull { it.id == qrValue || it.qrCodeData == qrValue }
                        when {
                            match == null -> toast("No campsite matches this QR code.")
                            !match.published -> toast("This campsite is not listed right now.")
                            else -> onFound(match)
                        }
                    },
                    onFailure = { error ->
                        Log.e("QRScan", "Could not load campsites", error)
                        toast("Could not load campsite details.")
                    }
                )
            }
            .addOnCanceledListener { Log.d("QRScan", "QR scanning was cancelled") }
            .addOnFailureListener { error ->
                Log.e("QRScan", "QR scanning failed", error)
                toast("Unable to scan QR code.")
            }
    }

    /** Admin removes a review, then the campsite's average and count are updated. */
    private fun deleteReview(
        controller: CampsiteController,
        campsite: Campsite,
        review: Review,
        onUpdated: (Campsite) -> Unit,
        onError: (String) -> Unit
    ) {
        DBConnector.db.collection("reviews").document(review.id).delete()
            .addOnSuccessListener {
                val newCount = if (campsite.ratingCount > 1) campsite.ratingCount - 1 else 0
                val newAvg = if (newCount > 0) ((campsite.averageRating * campsite.ratingCount) - review.rating) / newCount else 0.0
                val updated = campsite.copy(averageRating = newAvg, ratingCount = newCount)
                controller.updateCampsite(
                    campsite = updated,
                    onSuccess = { onUpdated(updated) },
                    onInvalid = { onError("Invalid campsite data") },
                    onFailure = { onError(it.message ?: "Failed to update rating") }
                )
            }
            .addOnFailureListener { onError(it.message ?: "Failed to delete review") }
    }

    /** Entrant adds one review per campsite, then the campsite's average and count are updated. */
    private fun addReview(
        controller: CampsiteController,
        campsite: Campsite,
        deviceId: String,
        currentUser: User?,
        rating: Int,
        text: String,
        onUpdated: (Campsite) -> Unit,
        onError: (String) -> Unit
    ) {
        val db = DBConnector.db
        db.collection("reviews")
            .whereEqualTo("campsiteId", campsite.id)
            .whereEqualTo("reviewerId", deviceId)
            .get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.isEmpty) {
                    onError("You have already reviewed this campsite.")
                    return@addOnSuccessListener
                }
                val newCount = campsite.ratingCount + 1
                val newAvg = ((campsite.averageRating * campsite.ratingCount) + rating) / newCount
                val updated = campsite.copy(averageRating = newAvg, ratingCount = newCount)
                val review = Review(
                    campsiteId = campsite.id,
                    reviewerId = deviceId,
                    rating = rating,
                    text = text,
                    reviewerName = currentUser?.name?.takeIf { it.isNotBlank() } ?: "Anonymous",
                    reviewerProfileImageUrl = currentUser?.profileImageUrl ?: ""
                )
                db.collection("reviews").add(review)
                    .addOnSuccessListener {
                        controller.updateCampsite(
                            campsite = updated,
                            onSuccess = { onUpdated(updated) },
                            onInvalid = { onError("Invalid campsite data") },
                            onFailure = { onError(it.message ?: "Failed to update") }
                        )
                    }
                    .addOnFailureListener { onError(it.message ?: "Failed to save review") }
            }
            .addOnFailureListener { onError(it.message ?: "Failed to check existing reviews") }
    }
}
