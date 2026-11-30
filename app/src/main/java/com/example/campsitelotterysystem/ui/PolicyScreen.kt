package com.example.campsitelotterysystem.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Purpose : Placeholder screen for App Policy & Guidelines (US 01.11.01).
 * Role : Opened from WelcomeScreen; returns via onBack(). Can be replaced by Mudit's full PolicyScreen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolicyScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("App Policy & Guidelines") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back to Welcome"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PolicySection(
                    title = "1. Purpose of the App",
                    body = "The Campsite Lottery System provides a platform for entrants " +
                            "to explore campsites, participate in campsite lotteries, " +
                            "manage reservations and communicate where supported."
                )

                PolicySection(
                    title = "2. User Accounts and Information",
                    body = "Users are responsible for keeping their profile information " +
                            "accurate. Information provided through the app should be " +
                            "appropriate and must not be used to impersonate another user."
                )

                PolicySection(
                    title = "3. Lottery Participation",
                    body = "Participation in a campsite lottery does not guarantee " +
                            "a reservation. Lottery outcomes are determined according " +
                            "to the rules configured for the applicable lottery."
                )

                PolicySection(
                    title = "4. Reservations",
                    body = "Users are expected to review campsite details and " +
                            "reservation rules before confirming a reservation. " +
                            "Cancellation and reservation actions should be completed " +
                            "through the available features of the app."
                )

                PolicySection(
                    title = "5. Appropriate Use",
                    body = "Users must not misuse the app, interfere with its " +
                            "operation, submit misleading information, or use its " +
                            "features to harass or harm other users."
                )

                PolicySection(
                    title = "6. Content and Images",
                    body = "Content, images and reviews submitted by users should " +
                            "be appropriate, relevant and respectful. Content that " +
                            "violates app rules may be subject to moderation."
                )

                PolicySection(
                    title = "7. Notifications",
                    body = "The app may provide notifications to communicate " +
                            "relevant updates. Users can manage notification " +
                            "preferences through the available settings."
                )

                PolicySection(
                    title = "8. Privacy",
                    body = "User information is used to support the functionality " +
                            "of the app. Users should avoid submitting sensitive " +
                            "personal information that is not required for app use."
                )

                PolicySection(
                    title = "9. Policy Updates",
                    body = "These policies may be updated as the app evolves. " +
                            "Users are encouraged to review the policy screen " +
                            "when changes are introduced."
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFF26D21),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Accept and Close", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    body: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}