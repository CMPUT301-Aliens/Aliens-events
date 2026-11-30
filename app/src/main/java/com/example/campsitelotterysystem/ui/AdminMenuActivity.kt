package com.example.campsitelotterysystem.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campsitelotterysystem.MainActivity
import com.example.campsitelotterysystem.db.getCurrentUserId
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme

/**
 * Purpose : Activity for the Admin Navigation & Role Switching Menu.
 * Role : Provides quick access to Admin tools (Dashboard, Media Moderation, Logs) and allows switching between Admin, Owner, and Entrant screens.
 * Outstanding issues : none
 */
class AdminMenuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CampsiteLotterySystemTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AdminMenuScreen(
                        modifier = Modifier.padding(innerPadding),
                        onNavigate = { intent ->
                            startActivity(intent)
                        },
                        onNavigateToEntrant = {
                            // Instead of just clearing back to MainActivity (which is stuck on AppScreen.WELCOME),
                            // we send a specific intent extra telling MainActivity to switch to AppScreen.SEARCH
                            val intent = Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                putExtra("START_AS_ENTRANT", true)
                            }
                            startActivity(intent)
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AdminMenuScreen(
    modifier: Modifier = Modifier,
    onNavigate: (Intent) -> Unit,
    onNavigateToEntrant: () -> Unit
) {
    val context = LocalContext.current
    val deviceId = getCurrentUserId(context)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // Orange Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(vertical = 32.dp, horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Quick access to your screens",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Column(modifier = Modifier.padding(16.dp)) {
            // Admin Tools Section
            Text(
                text = "Admin tools",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    MenuListItem(
                        text = "Dashboard",
                        isSelected = false,
                        onClick = {
                            onNavigate(Intent(context, AdminDashboardActivity::class.java))
                        }
                    )
                    HorizontalDivider()
                    MenuListItem(
                        text = "Media Moderation",
                        isSelected = false,
                        onClick = {
                            onNavigate(Intent(context, ImageGalleryActivity::class.java))
                        }
                    )
                    HorizontalDivider()
                    MenuListItem(
                        text = "Audit & Logs",
                        isSelected = false,
                        onClick = {
                            val intent = Intent(context, AdminDashboardActivity::class.java).apply {
                                putExtra("START_SCREEN", "LOGS")
                            }
                            onNavigate(intent)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Switch Role Section
            Text(
                text = "Switch role",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    RoleListItem(
                        text = "Admin",
                        isSelected = true,
                        onClick = { /* Already here */ }
                    )
                    HorizontalDivider()
                    RoleListItem(
                        text = "Campsite Owner",
                        isSelected = false,
                        onClick = {
                            onNavigate(Intent(context, OwnerDashboardActivity::class.java))
                        }
                    )
                    HorizontalDivider()
                    RoleListItem(
                        text = "Entrant",
                        isSelected = false,
                        onClick = onNavigateToEntrant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Opens that role's home screen using your admin profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Device ID: $deviceId",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * list for Admin tools (Dashboard, Media Moderation, Audit & Logs).
 */
@Composable
fun MenuListItem(text: String, isSelected: Boolean, onClick: () -> Unit) {
    val backgroundColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f) else Color.Transparent
    val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Placeholder for the icon box
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            // Using a simple text icon representation
            Text(if (text == "Dashboard") "📱" else if (text == "Media Moderation") "🖼️" else "📋", fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

/**
 * list for switching user roles (Admin, Campsite Owner, Entrant).
 */
@Composable
fun RoleListItem(text: String, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (text == "Admin") "🛡️" else if (text == "Campsite Owner") "⛺" else "👤", fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge
        )
        RadioButton(
            selected = isSelected,
            onClick = onClick
        )
    }
}
