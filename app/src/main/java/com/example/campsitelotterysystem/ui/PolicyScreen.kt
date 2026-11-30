package com.example.campsitelotterysystem.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.ui.components.AppCard
import com.example.campsitelotterysystem.ui.components.AppPage
import com.example.campsitelotterysystem.ui.components.DarkButton
import com.example.campsitelotterysystem.ui.theme.*

/**
 * Purpose : App Policy & Guidelines (US 01.11.01), styled like the storyboard: sections in a white
 *           card and a dark "Accept and Close" button pinned to the bottom.
 * Role : Opened from WelcomeScreen; returns via onBack().
 */
@Composable
fun PolicyScreen(
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    AppPage(
        title = "App Policy & Guidelines",
        subtitle = "Please read before using the app",
        onBack = onBack
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            AppCard(Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                PolicySection(
                    "1. Purpose of the App",
                    "The Campsite Lottery System provides a platform for entrants " +
                            "to explore campsites, participate in campsite lotteries, " +
                            "manage reservations and communicate where supported."
                )
                PolicySection(
                    "2. User Accounts and Information",
                    "Users are responsible for keeping their profile information " +
                            "accurate. Information provided through the app should be " +
                            "appropriate and must not be used to impersonate another user."
                )
                PolicySection(
                    "3. Lottery Participation",
                    "Participation in a campsite lottery does not guarantee " +
                            "a reservation. Lottery outcomes are determined according " +
                            "to the rules configured for the applicable lottery."
                )
                PolicySection(
                    "4. Reservations",
                    "Users are expected to review campsite details and " +
                            "reservation rules before confirming a reservation. " +
                            "Cancellation and reservation actions should be completed " +
                            "through the available features of the app."
                )
                PolicySection(
                    "5. Appropriate Use",
                    "Users must not misuse the app, interfere with its " +
                            "operation, submit misleading information, or use its " +
                            "features to harass or harm other users."
                )
                PolicySection(
                    "6. Content and Images",
                    "Content, images and reviews submitted by users should " +
                            "be appropriate, relevant and respectful. Content that " +
                            "violates app rules may be subject to moderation."
                )
                PolicySection(
                    "7. Notifications",
                    "The app may provide notifications to communicate " +
                            "relevant updates. Users can manage notification " +
                            "preferences through the available settings."
                )
                PolicySection(
                    "8. Privacy",
                    "User information is used to support the functionality " +
                            "of the app. Users should avoid submitting sensitive " +
                            "personal information that is not required for app use."
                )
                PolicySection(
                    "9. Policy Updates",
                    "These policies may be updated as the app evolves. " +
                            "Users are encouraged to review the policy screen " +
                            "when changes are introduced.",
                    last = true
                )
            }
        }

        DarkButton(
            "Accept and Close",
            onBack,
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp)
                .height(48.dp)
        )
    }
}

@Composable
private fun PolicySection(title: String, body: String, last: Boolean = false) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = Charcoal)
    Spacer(Modifier.height(4.dp))
    Text(body, style = MaterialTheme.typography.bodySmall, color = MutedText)
    if (!last) Spacer(Modifier.height(14.dp))
}
