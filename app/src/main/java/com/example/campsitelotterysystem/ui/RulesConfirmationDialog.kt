package com.example.campsitelotterysystem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.campsitelotterysystem.ui.components.PrimaryButton
import com.example.campsitelotterysystem.ui.theme.*

/**
 * Purpose : Pop-up showing a campsite's rules (#42). The winner must tick the box before "Confirm".
 * Role : Opened from LotteryWinScreen's "Rules & Guidelines" card.
 */
@Composable
fun RulesConfirmationDialog(
    campsiteName: String,
    rules: String,
    onAccept: () -> Unit,
    onCancel: () -> Unit,
) {
    var accepted by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = CardSurface,
        title = { Text("Rules for $campsiteName", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Text(
                    rules.ifBlank { "This campsite has no extra rules" },
                    style = MaterialTheme.typography.bodySmall,
                    color = Charcoal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(FieldSurface)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.clickable { accepted = !accepted },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = accepted,
                        onCheckedChange = { accepted = it },
                        colors = CheckboxDefaults.colors(checkedColor = BrandOrange)
                    )
                    Text("I have read and accept the rules", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { PrimaryButton("Confirm", onAccept, enabled = accepted) },
        dismissButton = { OutlinedButton(onClick = onCancel) { Text("Cancel", color = Charcoal) } }
    )
}
