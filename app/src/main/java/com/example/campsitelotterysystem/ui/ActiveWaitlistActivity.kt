package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB

import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery



/**
 * Purpose: Displays all waitlists user is currently in, and allows them to either unenroll or book if they're the winner.
 * Role: Allow user to interact with lotteries they're in waitlist for
 * Outstanding Issues: Confirmation pop-up for unenrollment is not implemented. Null values for lottery or campsite may cause crash, not tested throughly.
 */

//Following function is adapted from Anthropic, Claude
//(MS PAINT DIAGRAM OF REQUESTED UI TEMPLATE)
//Have list of kotlin class i want to display in this form, where blue is an image, yellow is a button, and all other colours are text. Need to display directly under other part of composible function
//5/11/2026
@Composable
fun WaitlistRow(
    inputLottery: Lottery,
    userId : String,
    modifier: Modifier = Modifier,
    updateBanner: (String, Boolean) -> Unit,
    displayNextScreen: (Lottery) -> Unit
) {
    var lottery by remember { mutableStateOf<Lottery?>(inputLottery) }
    var buttonError by remember {mutableStateOf(false)}
    var handleButtonPress = {}
    val campsiteController by remember {mutableStateOf(CampsiteController())}
    val lotteryController by remember {mutableStateOf(LotteryController(FirestoreLotteryDB(), FirestoreUserDB()))}
    var primaryCampsite by remember {mutableStateOf<Campsite?>(null)}
    var errorMessage by remember {mutableStateOf("")}
    var confirmationPopUp by remember {mutableStateOf(false)}


    LaunchedEffect(inputLottery.campsiteIds) {
        campsiteController.getCampsite(
            inputLottery.campsiteIds[0],
            onSuccess = { primaryCampsite = it },
            onFailure = { }
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {

        if (primaryCampsite == null) {
            Text("Could not load this campsite, please try again!")
        }
        else if (lottery == null) {
            Text("Could not load the lottery for this campsite, please try again!")
        }
        else {

            // Top section: image + three text lines
            Row(verticalAlignment = Alignment.Top) {
                AsyncImage(                       // Coil; swap for Image(painterResource(...)) if local
                    model = primaryCampsite?.promotionalImages?.firstOrNull(),
                    contentDescription = primaryCampsite?.description,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp)))


                Spacer(Modifier.width(12.dp))




                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = primaryCampsite!!.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = primaryCampsite!!.description,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = lottery?.let { "${it.registrationStartDate} - ${it.registrationEndDate}" } ?: "Lottery details could not be loaded. Please try reloading the page",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val uponExitConfirmation = {
                //attempt to leave lottery
                lotteryController.leaveWaitingList(
                    userId,
                    lottery!!,
                    onSuccess = {
                        updateBanner("Successfully unenrolled!", true)
                        lotteryController.getLotteryById(
                            lotteryId = lottery!!.id,
                            onSuccess = { updatedLottery -> lottery = updatedLottery },
                            onFailure = {
                                errorMessage = "Could not load lottery. "
                                lottery = null
                            })

                    },
                    onFailure = {
                        buttonError = true
                        updateBanner("Unenrolment failed.", false)
                    }
                )


            }

            // Bottom section: label left, button right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                var statusText: String = ""
                var buttonText: String = ""
                if ((lottery!!.status == "open") and (userId in lottery!!.waitingList)) {
                    statusText = "Open"; buttonText = "Leave"


                    handleButtonPress  = {confirmationPopUp = true}


                } else if ((lottery!!.status == "open") and (userId !in lottery!!.waitingList)) {
                    statusText = "Open"; buttonText = "Re-join"

                    handleButtonPress = {
                        //attempt to join lottery
                        lotteryController.joinWaitingList(
                            userId,
                            lottery!!,
                            onSuccess = {
                                updateBanner("Successfully enrolled!", true)


                            },
                            onInvalid = { reason -> updateBanner(reason, false) },
                            onFailure = {
                                buttonError = true
                                updateBanner("Enrolment failed.", false)
                            }
                        )
                        lotteryController.getLotteryById(
                            lotteryId = lottery!!.id,
                            onSuccess = { updatedLottery -> lottery = updatedLottery },
                            onFailure = {
                                errorMessage = "Could not load lottery. Please go back"
                                lottery = null
                            })

                    }


                } else if (lottery!!.status == "closed") {
                    statusText = "Closed"; buttonText = "No button"

                } else if ((lottery!!.status == "drawn") and (userId in lottery!!.winners)) {
                    statusText = "Won"; buttonText = "Book"

                    handleButtonPress = {displayNextScreen(lottery!!)}




                } else if ((lottery!!.status == "drawn") and (userId !in lottery!!.winners)) {
                    statusText = "Lost"; buttonText = "No button"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelLarge
                )

                if ((buttonText != "No button") and (!buttonError)) {
                    Button(onClick = handleButtonPress) { Text(buttonText) }
                }

                if (confirmationPopUp) {
                    ConfirmDangerDialog(
                        title = "Exit waitlist?",
                        text = "Are you sure you want to exit this waiting list?",
                        confirmLabel = "Leave waitlist",
                        onDismiss = { confirmationPopUp = false },
                        onConfirm = {
                            confirmationPopUp = false
                            uponExitConfirmation()
                        }
                    )
                }



            }

        }
    }
}






@Composable
fun ActiveWaitListActivity(
    userId : String,
    onOpenSearch : () -> Unit,
    onOpenProfile : () -> Unit
) {
    var bookingScreen by remember {mutableStateOf<Lottery?>(null)}
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }
    var bannerText by remember {mutableStateOf<String>(" ")}
    var isBannerGreen by remember { mutableStateOf<Boolean>(true) }


    val updateBanner: (String, Boolean) -> (Unit) = {text, bannerIsGreen ->
        bannerText = text
        isBannerGreen = bannerIsGreen }

    var menuExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var waitlists by remember { mutableStateOf<List<Lottery>>(emptyList())}
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(userId, isLoading) {
        lotteryController.getLotteriesWithUserInWaitlist(
            userId,
            onSuccess = { lotteries ->
                waitlists = lotteries
                isLoading = false
            },
            onFailure = { error ->
                errorMessage = "Couldn't load your waitlists. Please try again."
                isLoading = false
            }
        )
    }

    if (bookingScreen == null) {

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title + menu + search bar
            item {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Default.Menu, contentDescription = "Open menu")
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Explore / Search") },
                                    onClick = { menuExpanded = false
                                        onOpenSearch()})
                                DropdownMenuItem(
                                    text = { Text("Waitlists") },
                                    onClick = { menuExpanded = false })
                                DropdownMenuItem(
                                    text = { Text("Bookings") },
                                    onClick = { menuExpanded = false })
                                DropdownMenuItem(
                                    text = { Text("Profile") },
                                    onClick = { menuExpanded = false;
                                        onOpenProfile()}
                                )
                            }
                        }

                        Text(
                            text = "Active waiting lists",
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }

                }

            }

            items(waitlists, key = { it.id }) { item ->
                WaitlistRow(inputLottery = item,
                    userId = userId,
                    updateBanner = updateBanner,
                    displayNextScreen = {
                        bookingScreen = it


                    })
            }

        }
    }
    else {
        LotteryWinScreen(
            lottery = bookingScreen!!,
            onBack = {bookingScreen = null},
            onReserved = {bookingScreen = null; isLoading = true},
            onDeclined = {bookingScreen = null; isLoading = true})

    }

}