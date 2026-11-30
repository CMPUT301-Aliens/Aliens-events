package com.example.campsitelotterysystem.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import java.util.Date
import java.util.concurrent.TimeUnit



/**
 * Purpose : Page 2 of the campsite details (US 01.01.06, 01.02.01, 01.13.01): the "Lottery Information"
 *           card with the time left and waitlist size, and the Join / Leave Waiting List button.
 *           Anything passed in [extraContent] (the reviews and rating form) is shown below it.
 * Role : Opened from CampsiteDetailsScreen.kt and interacts with lottery controller.
 * Outstanding issues : Confirmation pop-up is not implemented.
 */

//The following function is adapted from Anthropic, Claude,
//"have kotlin date() object. how to get string representation of how many days/hours/minutes date is in future",
//11/25/2026
fun getTimeUntilLotteryEnd(endDate: Date?): String {
    if (endDate == null) {
        return "Error!"
    }
    val diffMs = endDate.time - System.currentTimeMillis()
    if (diffMs <= 0) return "the past"

    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs) % 24
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs) % 60

    if (days.toInt() != 0) {
        return (days.toString() + " Day(s)")
    }
    if (hours.toInt() != 0) {
        return (hours.toString() + " Hour(s)")
    }
    if (minutes.toInt() > 0) {
        return (minutes.toString() + " Minute(s)")
    } else return "<1 Minute!!"
}

@Composable
fun CampsiteDetailsScreen2(
    userId: String,
    campsite: Campsite,
    onBack: () -> Unit,
    extraContent: @Composable ColumnScope.() -> Unit = {}
) {
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }

    BackHandler { onBack() }

    var lottery by remember { mutableStateOf<Lottery?>(null) }
    var errorMessage by remember { mutableStateOf("") }
    // set to true if any error occurs such that lottery loads but button cannot determine correct state
    var buttonError by remember { mutableStateOf(false) }
    var isEnrolled by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }
    var bannerText by remember { mutableStateOf("") }
    var isBannerGreen by remember { mutableStateOf(true) }
    var confirmationPopUp by remember {mutableStateOf(false)}

    fun updateBanner(text: String, bannerIsGreen: Boolean) {
        bannerText = text
        isBannerGreen = bannerIsGreen
    }

    fun refreshLottery(id: String) {
        lotteryController.getLotteryById(
            lotteryId = id,
            onSuccess = { updatedLottery -> lottery = updatedLottery },
            onFailure = {
                errorMessage = "Could not load lottery. Please go back"
                lottery = null
            }
        )
    }

    LaunchedEffect(campsite.id) {
        lotteryController.getLotteryForCampsite(
            campsiteId = campsite.id,
            onSuccess = { campsiteLottery ->
                lottery = campsiteLottery
                isLoading = false
            },
            onFailure = {
                errorMessage = "Could not load lottery. Please go back"
                isLoading = false
            }
        )
        if (errorMessage == "") {
            lotteryController.getLotteriesWithUserInWaitlist(
                userId = userId,
                onSuccess = { usersLotteries -> isEnrolled = (lottery in usersLotteries) },
                onFailure = { buttonError = true }
            )
        }
    }

    AppPage(
        title = campsite.name,
        subtitle = "Lottery information, ratings & reviews",
        onBack = onBack
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val current = lottery
            val timeLeft = getTimeUntilLotteryEnd(current?.registrationEndDate)

            SectionCard("Lottery Information", trailing = {
                when {
                    isLoading -> {}
                    current == null -> StatusChip("No lottery", BlockedGrey, MutedText)
                    timeLeft == "the past" -> StatusChip("Registration closed", BlockedGrey, MutedText)
                    else -> StatusChip("$timeLeft left")
                }
            }) {
                when {
                    isLoading -> LoadingRow()

                    current == null -> Text(
                        if (errorMessage != "") "Error: $errorMessage"
                        else "This campsite does not currently have an open lottery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText
                    )

                    timeLeft == "the past" -> Text(
                        "The most recent lottery for this campsite has closed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedText
                    )

                    else -> {
                        InfoRow("Registration ends in", timeLeft)
                        InfoRow(
                            "Current waitlist",
                            if (current.waitlistCapacity == null) "${current.waitingList.size} people"
                            else "${current.waitingList.size} / ${current.waitlistCapacity} people"
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Join the wait list. You will receive a notification if you are selected in the lottery.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedText
                        )

                        if (bannerText.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            if (isBannerGreen) StatusChip(bannerText, SuccessGreenLight, SuccessGreen)
                            else StatusChip(bannerText, DangerRedLight, DangerRed)
                        }
                        Spacer(Modifier.height(10.dp))

                        // JOIN BUTTON
                        if (!buttonError && !isEnrolled) {
                            PrimaryButton("Join Waiting List", {
                                lotteryController.joinWaitingList(
                                    userId,
                                    current,
                                    onSuccess = {
                                        updateBanner("Successfully enrolled!", true)
                                        isEnrolled = true
                                    },
                                    onInvalid = { reason -> updateBanner(text = reason, bannerIsGreen = false) },
                                    onFailure = {
                                        buttonError = true
                                        updateBanner("Enrolment failed.", false)
                                    }
                                )
                                refreshLottery(current.id)
                            }, Modifier.fillMaxWidth())
                        }

                        // LEAVE BUTTON
                        val uponConfirmLeave = {


                            lotteryController.leaveWaitingList(
                                userId,
                                current,
                                onSuccess = {
                                    updateBanner(text = "Successfully unenrolled!", bannerIsGreen = true)
                                    isEnrolled = false
                                },
                                onFailure = {
                                    buttonError = true
                                    updateBanner("Unenrolment failed.", false)
                                }
                            )
                            refreshLottery(current.id)
                        }
                        if (!buttonError && isEnrolled) {
                            DangerOutlineButton("Leave Waiting List", {confirmationPopUp = true} , Modifier.fillMaxWidth())
                        }

                        if (buttonError) {
                            Text(
                                "Sorry, an error occurred regarding your registration status. Please return to the prior page and try again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (confirmationPopUp) {
                            ConfirmDangerDialog(
                                title = "Exit waitlist?",
                                text = "Are you sure you want to exit this waiting list?",
                                confirmLabel = "Leave waitlist",
                                onDismiss = { confirmationPopUp = false },
                                onConfirm = {
                                    confirmationPopUp = false
                                    uponConfirmLeave()
                                }
                            )
                        }
                    }
                }
            }

            extraContent()
            Spacer(Modifier.height(24.dp))
        }
    }
}
