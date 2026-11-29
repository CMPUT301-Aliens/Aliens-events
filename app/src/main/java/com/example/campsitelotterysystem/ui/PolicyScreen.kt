
package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PolicyScreen(onBack: () -> Unit) {
        Scaffold(
                topBar = {
                        TopAppBar(
                                title = { Text("App Policy") },
                                navigationIcon = {
                                        IconButton(onClick = onBack) {
                                                Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Back"
                                                )
                                        }
                                }
                        )
                },
                bottomBar = {
                        Surface(tonalElevation = 3.dp) {
                                Button(
                                        onClick = onBack,
                                        modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                        contentPadding = PaddingValues(vertical = 14.dp)
                                ) {
                                        Text("Accept and Close")
                                }
                        }
                }
        ) { innerPadding ->
                Column(
                        modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                        Text(
                                text = "Campsite Lottery System",
                                style = MaterialTheme.typography.headlineSmall
                        )

                        Text(
                                text = "App Policies",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                        )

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

                        Spacer(modifier = Modifier.height(8.dp))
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
                        color = MaterialTheme.colorScheme.primary
                )

                Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                )
        }
}

@Preview(showBackground = true)
@Composable
fun PolicyScreenPreview() {
        CampsiteLotterySystemTheme {
                PolicyScreen(onBack = {})
        }
}
