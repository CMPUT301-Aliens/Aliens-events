package com.example.campsitelotterysystem.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.campsitelotterysystem.db.DBConnector
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Review
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Purpose: Campsite details (US 01.01.05) laid out as the storyboard's two pages.
 *   Page 1: orange header with name, rating and price; photos; About this campsite; Amenities;
 *           Rules; Interactive Map (opens the phone's map app).
 *   Page 2 (CampsiteDetailsScreen2): Lottery Information, Ratings & Reviews, Leave a Rating.
 * Role: Loads the reviews and keeps the rating / review-removal logic here, then hands the reviews
 *       section to CampsiteDetailsScreen2 so it appears under the lottery card, as in the storyboard.
 *       Administrators can remove reviews.
 */
@Composable
fun CampsiteDetailsScreen(
    campsite: Campsite,
    userId: String,
    onBack: () -> Unit,
    isAdmin: Boolean = false,
    onDeleteReview: (Review, () -> Unit, (String) -> Unit) -> Unit = { _, _, _ -> },
    onRateCampsite: (Int, String, () -> Unit, (String) -> Unit) -> Unit = { _, _, _, _ -> }
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var reviews by remember { mutableStateOf<List<Review>>(emptyList()) }
    var reviewToDelete by remember { mutableStateOf<Review?>(null) }
    var nextPage by remember { mutableStateOf(false) }
    var ratingFormKey by remember { mutableIntStateOf(0) }

    DisposableEffect(campsite.id) {
        val listenerRegistration = DBConnector.db.collection("reviews")
            .whereEqualTo("campsiteId", campsite.id)
            .addSnapshotListener { querySnapshot, error ->
                if (error != null) return@addSnapshotListener
                if (querySnapshot != null) {
                    reviews = querySnapshot.documents.mapNotNull { doc ->
                        doc.toObject(Review::class.java)?.copy(id = doc.id)
                    }
                }
            }
        onDispose {
            listenerRegistration.remove()
        }
    }

    BackHandler { onBack() }

    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    /** Reviews + "Leave a Rating", shown on page 2 below the lottery card. */
    val reviewsSection: @Composable ColumnScope.() -> Unit = {
        SectionCard("Ratings & Reviews") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = BrandOrange, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(4.dp))
                Text(String.format(Locale.getDefault(), "%.1f", campsite.averageRating),
                    style = MaterialTheme.typography.titleLarge, color = BrandOrangeDark)
                Spacer(Modifier.width(8.dp))
                Text("${campsite.ratingCount} reviews", style = MaterialTheme.typography.labelSmall, color = MutedText)
            }
            Spacer(Modifier.height(8.dp))
            if (reviews.isEmpty()) {
                Text("No reviews yet.", style = MaterialTheme.typography.bodySmall, color = MutedText)
            } else {
                reviews.forEach { review ->
                    ReviewItem(review = review, isAdmin = isAdmin, onDeleteClick = { reviewToDelete = review })
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        key(ratingFormKey) {
            LeaveRatingCard(onSubmit = { rating, reviewText ->
                if (rating == 0) {
                    showMessage("Error: Please select a star rating.")
                } else {
                    onRateCampsite(
                        rating, reviewText,
                        { ratingFormKey++; showMessage("Rating saved successfully!") },
                        { errorMsg -> showMessage("Error: $errorMsg") }
                    )
                }
            })
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (!nextPage) {
            AppPage(
                title = campsite.name,
                onBack = onBack,
                headerBottom = {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(
                            "★ ${String.format(Locale.getDefault(), "%.1f", campsite.averageRating)} / 5",
                            Color.White, BrandOrangeDark
                        )
                        Text(
                            "$${campsite.pricePerNight}/night · Up to ${campsite.maximumOccupancy} guests",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // --------------------------------------------- photos
                    if (campsite.promotionalImages.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(campsite.promotionalImages) { imageUrl ->
                                PromoImage(imageUrl, campsite.name, Modifier.width(280.dp).height(180.dp))
                            }
                        }
                        if (campsite.promotionalImages.size > 1) {
                            Text(
                                "Swipe for ${campsite.promotionalImages.size} photos",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedText,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    } else {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BlockedGrey),
                            contentAlignment = Alignment.Center
                        ) { Text("No campsite images available", color = MutedText) }
                    }

                    // --------------------------------------------- about
                    SectionCard("About this campsite") {
                        Text(campsite.description.ifBlank { "No description available." }, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Text("Location", style = MaterialTheme.typography.labelMedium, color = MutedText)
                        Text(campsite.location, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Text("Amenities", style = MaterialTheme.typography.labelMedium, color = MutedText)
                        Spacer(Modifier.height(4.dp))
                        if (campsite.tags.isEmpty()) {
                            Text("No tags available.", style = MaterialTheme.typography.bodySmall, color = MutedText)
                        } else {
                            ChipFlow(campsite.tags)
                        }
                    }

                    // --------------------------------------------- rules
                    SectionCard("Rules and Policies") {
                        Text(campsite.rulesAndPolicy.ifBlank { "No rules or policies provided." }, style = MaterialTheme.typography.bodyMedium)
                    }

                    // --------------------------------------------- map
                    SectionCard("Interactive Map") {
                        val point = campsite.coordinates
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFDDE8D5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(18.dp).clip(CircleShape).background(BrandOrangeDark))
                                Spacer(Modifier.height(4.dp))
                                Text(campsite.location, style = MaterialTheme.typography.labelSmall, color = Charcoal)
                                if (point != null) {
                                    Text(
                                        String.format(Locale.US, "%.4f, %.4f", point.latitude, point.longitude),
                                        style = MaterialTheme.typography.labelSmall, color = MutedText
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlineOrangeButton("Open in Maps", {
                            val uri = if (point != null) {
                                Uri.parse("geo:${point.latitude},${point.longitude}?q=${point.latitude},${point.longitude}(${Uri.encode(campsite.name)})")
                            } else {
                                Uri.parse("geo:0,0?q=${Uri.encode(campsite.location)}")
                            }
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                .onFailure { showMessage("No map app found on this phone.") }
                        }, Modifier.fillMaxWidth())
                    }

                    PrimaryButton("Next: Lottery & Reviews  →", { nextPage = true }, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                }
            }
        } else {
            CampsiteDetailsScreen2(
                userId = userId,
                campsite = campsite,
                onBack = { nextPage = false },
                extraContent = reviewsSection
            )
        }

        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    reviewToDelete?.let { review ->
        ConfirmDangerDialog(
            title = "Remove Rating?",
            text = "This rating will be permanently removed.",
            confirmLabel = "Remove",
            onDismiss = { reviewToDelete = null },
            onConfirm = {
                onDeleteReview(review, {
                    reviewToDelete = null
                    reviews = reviews.filter { it.id != review.id }
                    showMessage("Rating removed successfully!")
                }, { errorMsg ->
                    reviewToDelete = null
                    showMessage("Error: $errorMsg")
                })
            }
        )
    }
}

/** Shows a promotional image whether it is stored as a link or as base64 text. */
@Composable
private fun PromoImage(data: String, name: String, modifier: Modifier) {
    val shape = RoundedCornerShape(12.dp)
    val bitmap = remember(data) { if (!data.startsWith("http")) base64ToBitmap(data) else null }
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), "$name image", modifier.clip(shape), contentScale = ContentScale.Crop)
    } else {
        AsyncImage(model = data, contentDescription = "$name image", modifier = modifier.clip(shape), contentScale = ContentScale.Crop)
    }
}

/** Orange-outlined amenity chips that wrap onto new lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(labels: List<String>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { StatusChip(it) }
    }
}

/**
 * The storyboard's "Leave a Rating" card: five stars, an optional comment and "Submit Rating".
 * Same checks as RateCampsiteDialog, shown in the page instead of a pop-up.
 */
@Composable
fun LeaveRatingCard(onSubmit: (Int, String) -> Unit) {
    var selectedRating by remember { mutableIntStateOf(0) }
    var reviewText by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    SectionCard("Leave a Rating") {
        Row {
            for (i in 1..5) {
                IconButton(onClick = { selectedRating = i; showError = false }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "$i Star",
                        tint = if (i <= selectedRating) BrandOrange else CardBorder,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
        if (showError) {
            Text("Error: Please select a star rating.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(6.dp))
        AppTextField(
            value = reviewText,
            onValueChange = { reviewText = it },
            label = "Add a comment (optional)",
            singleLine = false,
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Submit Rating", {
            if (selectedRating == 0) showError = true else onSubmit(selectedRating, reviewText)
        }, Modifier.fillMaxWidth())
    }
}

/** Pop-up version of the rating form, kept for any screen that still opens it. */
@Composable
fun RateCampsiteDialog(
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onDismiss, modifier = Modifier.background(Color.White, CircleShape)) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }
            Spacer(Modifier.height(6.dp))
            LeaveRatingCard(onSubmit)
        }
    }
}

/**
 * Displays a single review card on a campsite
 */
@Composable
fun ReviewItem(review: Review, isAdmin: Boolean, onDeleteClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FieldSurface)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (review.reviewerProfileImageUrl.isNotBlank()) {
                AsyncImage(
                    model = review.reviewerProfileImageUrl,
                    contentDescription = "Profile picture",
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(BrandOrange),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = "Default Profile", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(review.reviewerName.ifBlank { "Anonymous" }, style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(5) { i ->
                        Icon(
                            Icons.Filled.Star, contentDescription = null,
                            tint = if (i < review.rating) BrandOrange else CardBorder,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
            if (isAdmin) {
                TextButton(onClick = onDeleteClick) { Text("Remove", color = DangerRed, fontWeight = FontWeight.SemiBold) }
            }
        }
        if (review.text.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("“${review.text}”", style = MaterialTheme.typography.bodySmall, color = Charcoal)
        }
    }
}
