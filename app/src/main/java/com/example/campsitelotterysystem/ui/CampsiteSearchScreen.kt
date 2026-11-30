package com.example.campsitelotterysystem.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.controller.CampsiteController
import com.example.campsitelotterysystem.controller.MatchScoreCalculator
import com.example.campsitelotterysystem.model.Campsite
import com.example.campsitelotterysystem.model.Filter
import com.example.campsitelotterysystem.ui.components.*
import com.example.campsitelotterysystem.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Purpose : Entrant "Search Campsites" screen (US 01.01.01 search, US 01.01.02 filter,
 *           US 01.01.03 summary list, US 01.01.04 match ranking), matching the storyboard:
 *           orange header with the search box, "OR  Scan Promo QR Code", a Filters card,
 *           and a card for each result with a "View" button.
 * Role : Loads all campsites once through CampsiteController, then narrows them on the device.
 *        Filters are applied with filterCampsites, then the search text is matched against
 *        name, location and tags. Tapping a card hands that campsite to the caller, which
 *        opens the details screen. The menu button opens the storyboard's side menu.
 * Outstanding issues : Dates are typed as yyyy-MM-dd. The tents slider moves but is cosmetic:
 *                      it is not part of the filter yet. The map view toggle is not built.
 *                      Bookings and Scan QR show only when the caller passes those actions.
 */
@Composable
fun CampsiteSearchScreen(
    controller: CampsiteController,
    onCampsiteClick: (Campsite) -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenWaitlists: () -> Unit = {},
    onOpenBookings: (() -> Unit)? = null,
    onOpenNotifications: (() -> Unit)? = null,
    onScanQr: (() -> Unit)? = null
) {
    var searchText by remember { mutableStateOf("") }
    var allCampsites by remember { mutableStateOf<List<Campsite>>(emptyList()) }
    var applied by remember { mutableStateOf(Filter()) }
    var errorMessage by remember { mutableStateOf("") }

    // Filter inputs (draft values, applied when "Apply filters" is tapped)
    val format = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.CANADA).apply { isLenient = false }
    }
    var location by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var people by remember { mutableFloatStateOf(0f) }
    var tents by remember { mutableFloatStateOf(0f) } // cosmetic, not used by the filter
    var filterError by remember { mutableStateOf<String?>(null) }
    var filtersOpen by remember { mutableStateOf(true) }
    val matchScore = remember { MatchScoreCalculator() }
    var rankByMatch by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    fun closeMenu(then: () -> Unit = {}) {
        scope.launch { drawerState.close() }
        then()
    }
    BackHandler(enabled = drawerState.isOpen) { closeMenu() }

    fun parse(text: String): Date? =
        if (text.isBlank()) null else runCatching { format.parse(text) }.getOrNull()

    // Load campsites when screen opens.
    LaunchedEffect(controller) {
        controller.getAllCampsites(
            onSuccess = { results ->
                allCampsites = results
                errorMessage = ""
            },
            onFailure = {
                errorMessage = it.message ?: "Unable to load campsites."
            }
        )
    }

    // Filter first, then apply the name/location/tag search on top.
    val searchTerm = searchText.trim()
    fun matchesSearch(c: Campsite) = searchTerm.isBlank() ||
            c.name.contains(searchTerm, ignoreCase = true) ||
            c.location.contains(searchTerm, ignoreCase = true) ||
            c.tags.any { it.contains(searchTerm, ignoreCase = true) }
    val ranked: List<Pair<Campsite, Int?>> =
        if (rankByMatch) matchScore.rank(allCampsites.filter { matchesSearch(it) }, applied)
        else controller.filterCampsites(allCampsites, applied).filter { matchesSearch(it) }.map { it to null }
    val campsites = ranked.map { it.first }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerContent(
                subtitle = "Quick access to core screens",
                items = buildList {
                    add(DrawerItem("Explore / Search", { closeMenu() }, selected = true))
                    add(DrawerItem("Waitlists", { closeMenu(onOpenWaitlists) }))
                    if (onOpenBookings != null) add(DrawerItem("Bookings", { closeMenu(onOpenBookings) }))
                    if (onOpenNotifications != null) add(DrawerItem("Notifications", { closeMenu(onOpenNotifications) }))
                    add(DrawerItem("Profile", { closeMenu(onOpenProfile) }))
                }
            )
        }
    ) {
        AppPage(
            title = "Search Campsites",
            onMenu = { scope.launch { drawerState.open() } },
            headerBottom = {
                Spacer(Modifier.height(12.dp))
                // Search box + "Go"
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Enter campsite name, place or tag") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        trailingIcon = {
                            if (searchText.isNotEmpty()) {
                                IconButton(onClick = { searchText = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = BrandOrangeDark
                        )
                    )
                    DarkButton("Go", { searchText = searchText.trim() })
                }
                if (onScanQr != null) {
                    Text(
                        "OR",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp)
                    )
                    OutlinedButton(
                        onClick = onScanQr,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White.copy(alpha = 0.2f), contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White)
                    ) { Text("Scan Promo QR Code") }
                }
            }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ------------------------------------------- Filters
                item {
                    SectionCard("Filters", trailing = {
                        TextButton(onClick = { filtersOpen = !filtersOpen }) {
                            Text(if (filtersOpen) "Hide" else "Show", color = BrandOrangeDark)
                        }
                    }) {
                        if (filtersOpen) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppTextField(location, { location = it }, "Location", Modifier.weight(1f), placeholder = "Banff, AB")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppTextField(start, { start = it }, "Start date", Modifier.weight(1f), placeholder = "yyyy-MM-dd")
                                AppTextField(end, { end = it }, "End date", Modifier.weight(1f), placeholder = "yyyy-MM-dd")
                            }
                            Spacer(Modifier.height(8.dp))
                            CountSlider(
                                caption = "Select # Guests",
                                label = "# People",
                                value = people,
                                onValueChange = { people = it },
                                max = 20
                            )
                            // Cosmetic only: tents are not part of Filter yet, so this does not change the results.
                            CountSlider(
                                caption = "Select # Tents",
                                label = "# Tents",
                                value = tents,
                                onValueChange = { tents = it },
                                max = 10
                            )
                            filterError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Apply filters", {
                                    val s = parse(start)
                                    val e = parse(end)
                                    when {
                                        (start.isNotBlank() || end.isNotBlank()) && (s == null || e == null) ->
                                            filterError = "Enter both dates as yyyy-MM-dd."
                                        s != null && e != null && e.before(s) ->
                                            filterError = "End date must not be before start date."
                                        else -> {
                                            filterError = null
                                            applied = Filter(
                                                location.trim(),
                                                if (s != null && e != null) Pair(s, e) else null,
                                                people.toInt()
                                            )
                                        }
                                    }
                                }, Modifier.weight(1f))
                                OutlineOrangeButton("Reset", {
                                    location = ""; start = ""; end = ""; people = 0f; tents = 0f
                                    filterError = null
                                    applied = Filter()
                                }, Modifier.weight(1f))
                            }
                        }
                    }
                }

                // ------------------------------------------- Results header
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Results", style = MaterialTheme.typography.titleMedium)
                            if (errorMessage.isEmpty()) {
                                Text("${campsites.size} campsites found", style = MaterialTheme.typography.labelSmall, color = MutedText)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Switch(
                                checked = rankByMatch,
                                onCheckedChange = { rankByMatch = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = BrandOrange, checkedThumbColor = Color.White)
                            )
                            Text("Rank by match", style = MaterialTheme.typography.labelSmall, color = MutedText)
                        }
                    }
                    if (errorMessage.isNotEmpty()) {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error)
                    } else if (campsites.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("No matching campsites found.", color = MutedText)
                    }
                }

                // ------------------------------------------- Result cards
                if (errorMessage.isEmpty()) {
                    items(ranked) { (campsite, score) ->
                        CampsiteResultCard(campsite, score) { onCampsiteClick(campsite) }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}

/** One search result: picture, name, rating, location, guests, price, tags and a "View" button. */
@Composable
fun CampsiteResultCard(campsite: Campsite, score: Int?, onView: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onView) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CampsiteThumb(campsite.promotionalImages.firstOrNull(), Modifier.size(width = 88.dp, height = 88.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(campsite.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f), maxLines = 1)
                    Icon(Icons.Filled.Star, contentDescription = null, tint = BrandOrange, modifier = Modifier.size(14.dp))
                    Text(" ${String.format(Locale.getDefault(), "%.1f", campsite.averageRating)} / 5",
                        style = MaterialTheme.typography.labelSmall, color = BrandOrangeDark)
                }
                Text(campsite.location, style = MaterialTheme.typography.bodySmall, color = MutedText, maxLines = 1)
                Text("Up to ${campsite.maximumOccupancy} guests", style = MaterialTheme.typography.bodySmall, color = MutedText)
                Text("$${campsite.pricePerNight} / night", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                if (campsite.tags.isNotEmpty()) {
                    Text(campsite.tags.joinToString(" · "), style = MaterialTheme.typography.labelSmall,
                        color = BrandOrangeDark, maxLines = 1)
                }
            }
        }
        if (campsite.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(campsite.description, style = MaterialTheme.typography.bodySmall, color = MutedText, maxLines = 2)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (score != null) StatusChip("Match $score%")
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onView,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = Charcoal, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) { Text("View  →", style = MaterialTheme.typography.labelMedium) }
        }
    }
}

/**
 * Orange count slider used by the Filters card: a small grey caption, the label with the current
 * value ("any" at 0), and a stepped slider from 0 to [max].
 */
@Composable
fun CountSlider(
    caption: String,
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    max: Int,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Text(caption, style = MaterialTheme.typography.labelSmall, color = MutedText)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            StatusChip(if (value.toInt() == 0) "any" else value.toInt().toString())
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..max.toFloat(),
            steps = max - 1,
            colors = SliderDefaults.colors(
                thumbColor = BrandOrange,
                activeTrackColor = BrandOrange,
                inactiveTrackColor = BrandOrangeLight,
                activeTickColor = Color.White.copy(alpha = 0.7f),
                inactiveTickColor = BrandOrange.copy(alpha = 0.5f)
            )
        )
    }
}
