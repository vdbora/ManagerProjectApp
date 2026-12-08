package com.example.managerproject.ui.board

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.managerproject.data.model.TaskStatus

/** Label shown for each status. */
fun TaskStatus.label(): String = when (this) {
    TaskStatus.TODO -> "To Do"
    TaskStatus.IN_PROGRESS -> "In Progress"
    TaskStatus.DONE -> "Done"
}

/** Dialog to add a column: a name and which status (colour) it represents. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddColumnDialog(onConfirm: (String, TaskStatus) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf(TaskStatus.TODO) }
    var showError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add column") },
        text = {
            // Scrolls if the dialog is taller than a phone in landscape
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Column name") },
                    singleLine = true,
                    isError = showError && name.isBlank(),
                    supportingText = { if (showError && name.isBlank()) Text("Name is required") },
                )
                Text("Status", style = MaterialTheme.typography.labelLarge)
                // Material 3 segmented button: three exclusive options, all visible at once
                SingleChoiceSegmentedButtonRow {
                    TaskStatus.entries.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = status == option,
                            onClick = { status = option },
                            shape = SegmentedButtonDefaults.itemShape(index, TaskStatus.entries.size),
                            label = { Text(option.label(), maxLines = 1) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                showError = true
                if (name.isNotBlank()) onConfirm(name, status)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Confirmation before deleting a column, because its cards are deleted too. */
@Composable
fun DeleteColumnDialog(column: ColumnWithCards, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Delete \"${column.column.title}\"?") },
        text = { Text("The column and its ${column.cards.size} cards will be deleted.") },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
