package com.example.campsitelotterysystem.ui

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment





@Composable
fun RulesConfirmationDialog(
    campsiteName : String,
    rules : String,
    onAccept: () -> Unit,
    onCancel: () -> Unit,
){
    var accepted by remember {mutableStateOf(false)}

    AlertDialog(
        onDismissRequest = onCancel,
        title = {Text("Rules for $campsiteName")},
        text = {
                Column {
                    Text(
                        rules.ifBlank {"This campsite has no extra rules"},
                        modifier = Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = accepted , onCheckedChange = {accepted = it })
                        Text("I have read and accept the rules")
                    }
                }
            },
                confirmButton = {
                    Button(enabled = accepted , onClick = onAccept) {Text("Confirm")}
                },
                dismissButton = {
                    OutlinedButton(onClick = onCancel) {Text("Cancel")}
                }
            )
        }
