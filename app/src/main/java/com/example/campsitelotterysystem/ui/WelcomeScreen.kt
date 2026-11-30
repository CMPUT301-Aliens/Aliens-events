package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.campsitelotterysystem.R
import com.example.campsitelotterysystem.db.FirestoreUserDB
import com.example.campsitelotterysystem.db.UserDB
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.model.User

/**
 * Purpose : Entry screen for the app (US 01.09.01, US 03.11.01, US 01.11.01)
 * Role : Automatically signs in or registers the user via Device ID, lets them choose
 *        Entrant, Campsite Owner, or Administrator mode, and opens App Policy & Guidelines
 */
@Composable
fun WelcomeScreen(
    userDB: UserDB = remember { FirestoreUserDB() },
    deviceId: String? = null,
    onSelectEntrant: (User) -> Unit,
    onSelectOwner: (User) -> Unit,
    onSelectAdmin: (User) -> Unit,
    onOpenPolicy: () -> Unit
) {
    val context = LocalContext.current
    val resolvedDeviceId = remember(deviceId) {
        deviceId ?: getCurrentUserId(context) ?: "test-device-id"
    }

    var currentUser by remember { mutableStateOf<User?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isUpdatingRole by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Automatically sign in / register with Device ID on launch (US 01.09.01)
    LaunchedEffect(resolvedDeviceId) {
        userDB.getOrCreateUser(
            deviceId = resolvedDeviceId,
            onSuccess = { user ->
                currentUser = user
                isLoading = false
                errorMessage = null
            },
            onFailure = {
                isLoading = false
                errorMessage = "Could not sign in with Device ID. Check your connection."
            }
        )
    }

    fun chooseRole(role: String, navigate: (User) -> Unit) {
        val user = currentUser ?: return
        isUpdatingRole = true
        errorMessage = null

        // US #50: Preserve admin role if the user is already an admin so role switching doesn't weaken admin permissions
        val targetRole = if (user.role == "admin") "admin" else role
        val updated = user.copy(role = targetRole)
        userDB.updateProfile(
            user = updated,
            onSuccess = {
                currentUser = updated
                isUpdatingRole = false
                navigate(updated)
            },
            onFailure = {
                isUpdatingRole = false
                errorMessage = "Could not switch role. Please try again."
            }
        )
    }

    val buttonsEnabled = currentUser != null && !isLoading && !isUpdatingRole

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFFFAFAFA)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Top Logo, Title, and Auto Sign-In Status
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFD9D9D9)),
                    contentAlignment = Alignment.Center
                ) {
                    // if you want to change the app logo, add png to app/src/main/res/drawable
                    // Replace R.drawable.logo with R.drawable.<filename> once added.
                    AsyncImage(
                        model = R.drawable.logo,
                        contentDescription = "Alberta Campsite Lottery System Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Alberta Campsite Lottery\nSystem",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F242B),
                    textAlign = TextAlign.Center,
                    lineHeight = 30.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isLoading) {
                        "Signing in automatically with Device ID..."
                    } else {
                        "Signed in automatically with Device ID"
                    },
                    fontSize = 13.sp,
                    color = Color(0xFF6B7280),
                    textAlign = TextAlign.Center
                )

                if (isLoading || isUpdatingRole) {
                    Spacer(modifier = Modifier.height(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFFF26D21)
                    )
                }

                errorMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Middle Role Selection Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "What kind of user are you?",
                    fontSize = 14.sp,
                    color = Color(0xFF4B5563),
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                // 1. Entrant (Yellow/Gold)
                Button(
                    onClick = { chooseRole("entrant", onSelectEntrant) },
                    enabled = buttonsEnabled,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF5B027),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Entrant", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }

                // 2. Campsite Owner (Orange)
                Button(
                    onClick = { chooseRole("owner", onSelectOwner) },
                    enabled = buttonsEnabled,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF26D21),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Campsite Owner", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }

                // 3. Administrator (Dark Burnt Orange)
                Button(
                    onClick = { chooseRole("admin", onSelectAdmin) },
                    enabled = buttonsEnabled,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD94E1F),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Administrator", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Bottom Policy Button
            Button(
                onClick = onOpenPolicy,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF1F242B),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(42.dp)
            ) {
                Text(
                    text = "App Policy & Guidelines",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}