package com.example.campsitelotterysystem.ui

import android.service.autofill.Validators.or
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.campsitelotterysystem.controller.NotificationController
import com.example.campsitelotterysystem.db.FirestoreNotificationDB
import com.example.campsitelotterysystem.model.Notification
import com.example.campsitelotterysystem.model.User
import java.util.Date

@Composable
fun NotificationRow(notification : Notification,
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
    } else {
        header = notification.type
    }



    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row() {
            Text(header)
            Column(modifier = Modifier.weight(1f)) {
                Text(notification.timestamp.toString())
                Text(notification.senderId)
                Text(notification.messageContent)
            }

            if (notification.type = "won") {
                Button(onClick =)
            }
        }

    }
}


@Composable
fun ViewIncomingNotifications(userId : String) {



    Text("View Incoming Notifications")
    val controller by remember {mutableStateOf<NotificationController>( NotificationController(FirestoreNotificationDB()))}
    var incomingNotifications = remember {mutableStateListOf<Notification>()}
    var failureReadingNotifications by remember {mutableStateOf(false)}
    var loading by remember {mutableStateOf(true)}
    val bookLottery : () -> = {lottery -> }

    LaunchedEffect(Unit) {
        //i create a User object with the id of the current user as i do not think i have access to the user themself
        //the function being called literally just extracts the id from the user object anyways so it doesnt matter
        //except doing it the better way would involve rewriting said function
        controller.getIncomingNotifications(recipient = User(deviceId = userId),
            onSuccess = {notifications -> incomingNotifications =
                notifications as SnapshotStateList<Notification>
            },
            onFailure = {
                failureReadingNotifications = true
            }
        )

    }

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
                )


        }
    }
}
}


