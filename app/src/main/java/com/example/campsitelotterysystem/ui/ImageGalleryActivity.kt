package com.example.campsitelotterysystem.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.campsitelotterysystem.ui.theme.CampsiteLotterySystemTheme

/**
 * Purpose: Activity hosting the Image Gallery UI on its own.
 * Role: The admin menu now shows the gallery directly; this activity is kept for anything
 *       that still opens it, and shows a back button instead of the menu.
 * Outstanding Issues: None
 */
class ImageGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CampsiteLotterySystemTheme {
                ImageGalleryScreen(onBack = { finish() })
            }
        }
    }
}
