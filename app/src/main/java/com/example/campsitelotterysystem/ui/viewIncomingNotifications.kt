package com.example.campsitelotterysystem.ui


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.magnifier
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campsitelotterysystem.controller.LotteryController
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreLotteryDB
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.model.Lottery
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.model.User
import java.util.Date
/**
 * Purpose: Displays all notifications user has, and allows them to book corresponding lottery if they're the winner.
 * Role: Allow user to view notifications they recieve
 * Outstanding Issues:
 */
@Composable
fun NotificationRow(notification : Notification,
                    bookLottery : (String) -> (Unit),
                    modifier : Modifier = Modifier,
                    ) {
    var header by remember { mutableStateOf("Default Header") }

    if (notification.type == "won") {
        header = "Lottery Won"
    } else if ((notification.type == "lost") or (notification.type == "lottery_loss")) {
        header = "Lottery Lost"
    } else if (notification.type == "campsite_update") {
        header = "Campsite Update"
    } else if (notification.type == "cancellation") {
        header = "Cancellation"
        //The following else statement is adapted from Anthropic, Claude,
        //'Kotlin code that upon receiving a string of form "abc_def" outputs string of the form "Abc Def"'
        //11/30/2026
    } else {
        header = notification.type.split("_")
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
    }



    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row {Text(header, fontSize = 15.sp)}

                Row{Text(notification.timestamp.toString(), fontSize = 12.sp)}

                Row{Text("\nFrom: " + notification.senderId)}
                Row{Text("\n" + notification.messageContent)}
            }

//            if (notification.type == "won") {
//                Button(onClick = { bookLottery(notification.lotteryId) }) {Text("Book")}
            }
        }





@Composable
fun ViewIncomingNotifications(userId : String, onBack : () -> (Unit)) {
    var bookingError by remember { mutableStateOf("   ") }


    val controller by remember {
        mutableStateOf<NotificationController>(
            NotificationController(
                FirestoreNotificationDB()
            )
        )
    }

    val incomingNotifications = remember { mutableStateListOf<Notification>() }
    var failureReadingNotifications by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var bookingLottery by remember { mutableStateOf<Lottery?>(null) }
    val lotteryController = remember { LotteryController(FirestoreLotteryDB(), FirestoreUserDB()) }



    LaunchedEffect(loading) {
        //i create a User object with the id of the current user as i do not think i have access to the user themself
        //the function being called literally just extracts the id from the user object anyways so it doesnt matter
        //except doing it the better way would involve rewriting said function
        controller.getIncomingNotifications(
            recipient = User(deviceId = userId),
            onSuccess = { notifications ->
                incomingNotifications.clear()
                incomingNotifications.addAll(notifications)
                loading = false

            },
            onFailure = {
                failureReadingNotifications = true
                loading = false
            }
        )

    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 30.dp)) {
        if (bookingLottery == null) {

            Button(onClick = onBack) { Text("Go back") }


            //normally i'd implement a more exhaustive error system
            //but luckily theres only like 2 places a read can fail
            //and time constraints
            Text(bookingError)



            Text("View Incoming Notifications")


            if (failureReadingNotifications and !loading) {
                Text("Sorry, we couldn't load your notifications")
            }





            if (!failureReadingNotifications) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)

                ) {
                    items(incomingNotifications, key = { it.id }) { item ->
                        NotificationRow(
                            notification = item,
                            bookLottery = {
                                lotteryController.getLotteryById(
                                    it,
                                    onSuccess = { lottery ->
                                        bookingLottery = lottery; bookingError = "   "
                                    },
                                    onFailure = {
                                        bookingError =
                                            "Sorry, we couldn't load the lottery corresponding to this notification. Please try again."
                                    })
                            }
                        )


                    }
                }
            }
        } else {
            LotteryWinScreen(
                lottery = bookingLottery!!,
                onBack = { bookingLottery = null },
                onReserved = { bookingLottery = null; loading = true },
                onDeclined = { bookingLottery = null; loading = true })

        }
    }
}


