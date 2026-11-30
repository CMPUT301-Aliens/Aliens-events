package com.example.campsitelotterysystem.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.ui.theme.*

/**
 * Purpose : Shared building blocks so every screen matches the Figma storyboard
 *           (orange header, cream background, white rounded cards, pill tabs,
 *           orange / dark / green / salmon buttons, side menu).
 * Role : Pure UI. No screen logic or database calls live here.
 */

// ------------------------------------------------------------------------------------
//                                      HEADER
// ------------------------------------------------------------------------------------

/**
 * Orange banner at the top of every storyboard screen: a round menu or back button,
 * a bold white title and a small subtitle.
 *
 * @param applyStatusBarPadding true when the screen draws edge to edge, so the orange
 *        also fills the area behind the status bar. Set false if the parent already pads it.
 */
@Composable
fun AppHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    applyStatusBarPadding: Boolean = true,
    trailing: @Composable (RowScope.() -> Unit)? = null,
    bottomContent: @Composable (ColumnScope.() -> Unit)? = null
) {
    Surface(color = BrandOrange, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val click = onBack ?: onMenu
                if (click != null) {
                    IconButton(
                        onClick = click,
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color.White.copy(alpha = 0.28f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (onBack != null) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.Menu,
                            contentDescription = if (onBack != null) "Go back" else "Open menu",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                trailing?.invoke(this)
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
            }
            bottomContent?.invoke(this)
        }
    }
}

/** Cream page with the orange header on top and the content below it. */
@Composable
fun AppPage(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    applyStatusBarPadding: Boolean = true,
    headerTrailing: @Composable (RowScope.() -> Unit)? = null,
    headerBottom: @Composable (ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxSize()
            .background(CreamBackground)
    ) {
        AppHeader(title, subtitle, onBack, onMenu, applyStatusBarPadding, headerTrailing, headerBottom)
        content()
    }
}

// ------------------------------------------------------------------------------------
//                                       CARDS
// ------------------------------------------------------------------------------------

/** White rounded card with a thin border, used for every list item in the storyboard. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 12.dp,
    containerColor: Color = CardSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val border = BorderStroke(1.dp, CardBorder)
    val shape = RoundedCornerShape(12.dp)
    val inner: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(contentPadding), content = content)
    }
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shape, colors = colors, border = border, content = inner)
    } else {
        Card(modifier = modifier, shape = shape, colors = colors, border = border, content = inner)
    }
}

/** A card with a small grey section label on top ("Waitlist Overview", "Booking Details", ...). */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AppCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Charcoal, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/** Small stat tile ("128 Campsites", "2 Active lotteries"). */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, caption: String? = null) {
    AppCard(modifier, contentPadding = 10.dp) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedText)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = Charcoal)
        if (caption != null) Text(caption, style = MaterialTheme.typography.labelSmall, color = MutedText)
    }
}

/** Grey-cream box with a small label and a bold value; clickable when [onClick] is given (date fields). */
@Composable
fun LabeledValueBox(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(FieldSurface)
            .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedText)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Charcoal)
    }
}

/** "Label .......... value" row used inside detail cards. */
@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedText, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Charcoal, textAlign = TextAlign.End)
    }
}

/** Small rounded status chip ("Confirmed", "Pending", "Lottery open", "2 days left"). */
@Composable
fun StatusChip(text: String, background: Color = BrandOrangeLight, content: Color = BrandOrangeDark, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = content,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** Round avatar with initials, as in the chat header and profile screens. */
@Composable
fun InitialsAvatar(name: String, size: Dp = 40.dp, background: Color = Color.White.copy(alpha = 0.85f), textColor: Color = BrandOrangeDark) {
    val initials = name.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }
    Box(Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(initials, style = MaterialTheme.typography.labelLarge, color = textColor)
    }
}

// ------------------------------------------------------------------------------------
//                                    TABS & INPUTS
// ------------------------------------------------------------------------------------

/** Orange / white toggle: "Notification Logs | Message Logs", "Campsites | Profiles & Owners", ... */
@Composable
fun PillTabs(tabs: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tabs.forEachIndexed { i, label ->
            val on = i == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (on) BrandOrange else CardSurface)
                    .border(1.dp, if (on) BrandOrange else CardBorder, RoundedCornerShape(8.dp))
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) Color.White else Charcoal,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/** White text field with a light border, matching the storyboard inputs. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder != null) { { Text(placeholder) } } else null,
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = keyboardOptions,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(8.dp),
        colors = appTextFieldColors()
    )
}

@Composable
fun appTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = CardSurface,
    unfocusedContainerColor = CardSurface,
    disabledContainerColor = FieldSurface,
    focusedBorderColor = BrandOrange,
    unfocusedBorderColor = CardBorder,
    disabledBorderColor = CardBorder,
    focusedLabelColor = BrandOrangeDark,
    cursorColor = BrandOrangeDark,
    disabledTextColor = Charcoal
)

// ------------------------------------------------------------------------------------
//                                      BUTTONS
// ------------------------------------------------------------------------------------

private val ButtonShape = RoundedCornerShape(8.dp)

/** Main orange action button ("Join Waiting List", "Publish Lottery Listing", ...). */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = BrandOrange, contentColor = Color.White,
            disabledContainerColor = BrandOrange.copy(alpha = 0.4f), disabledContentColor = Color.White
        )
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Green button ("Save Changes", "Confirm & Reserve Dates", "Send"). */
@Composable
fun SuccessButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = SuccessGreen, contentColor = Color.White,
            disabledContainerColor = SuccessGreen.copy(alpha = 0.4f), disabledContentColor = Color.White
        )
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Salmon delete / remove / ban / decline button. */
@Composable
fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = DangerRed, contentColor = Color.White,
            disabledContainerColor = DangerRed.copy(alpha = 0.4f), disabledContentColor = Color.White
        )
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Salmon-outlined button ("Reject / Cancel Reservation"). */
@Composable
fun DangerOutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = ButtonShape,
        border = BorderStroke(1.dp, DangerRed),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

/** Black button ("View / Edit Campsite", "+ Register New Campsite", "Accept and Close"). */
@Composable
fun DarkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(containerColor = Charcoal, contentColor = Color.White)
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** Orange-outlined secondary button ("View Bookings Calendar", "Manage Lottery", "Message Guest"). */
@Composable
fun OutlineOrangeButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick, enabled = enabled, modifier = modifier, shape = ButtonShape,
        border = BorderStroke(1.dp, if (enabled) BrandOrange else CardBorder),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandOrangeDark)
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

// ------------------------------------------------------------------------------------
//                                     SIDE MENU
// ------------------------------------------------------------------------------------

data class DrawerItem(val label: String, val onClick: () -> Unit, val selected: Boolean = false)

/**
 * The storyboard's slide-out "Menu" panel: orange header, then the list of screens,
 * with the current screen highlighted in orange. Put it inside ModalNavigationDrawer's drawerContent.
 */
@Composable
fun AppDrawerContent(
    items: List<DrawerItem>,
    title: String = "Menu",
    subtitle: String = "Quick access to your screens",
    sectionLabel: String? = null,
    footer: @Composable (ColumnScope.() -> Unit)? = null
) {
    ModalDrawerSheet(
        drawerContainerColor = CardSurface,
        drawerShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
        modifier = Modifier.width(280.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(BrandOrange)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
        }
        Spacer(Modifier.height(12.dp))
        if (sectionLabel != null) {
            Text(sectionLabel, style = MaterialTheme.typography.labelSmall, color = MutedText, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }
        items.forEach { item ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (item.selected) BrandOrange else Color.Transparent)
                    .clickable(onClick = item.onClick)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Text(
                    item.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (item.selected) Color.White else Charcoal
                )
            }
        }
        footer?.invoke(this)
    }
}
