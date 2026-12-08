package com.example.managerproject.ui.cardedit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.managerproject.data.local.entity.Priority
import com.example.managerproject.ui.AppViewModelProvider
import com.example.managerproject.ui.adaptive.isShort
import com.example.managerproject.ui.adaptive.isWide
import com.example.managerproject.ui.adaptive.windowSizeClass
import com.example.managerproject.ui.components.Formatters
import java.io.File

/**
 * Add / Edit card form.
 *
 * @param photoFromCamera path sent back by the Camera screen (null when there is none).
 * @param onPhotoConsumed called once the path has been put into the form.
 */
@Composable
fun CardEditScreen(
    onClose: () -> Unit,
    onTakePhoto: () -> Unit,
    photoFromCamera: String?,
    onPhotoConsumed: () -> Unit,
    viewModel: CardEditViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    // Close the screen once, when the ViewModel reports that saving finished
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event == CardEditEvent.Saved) onClose()
        }
    }

    // A new photo came back from the Camera screen
    LaunchedEffect(photoFromCamera) {
        if (photoFromCamera != null) {
            viewModel.onPhotoChange(photoFromCamera)
            onPhotoConsumed()
        }
    }

    // Cancel path: ask before throwing away typed changes
    val tryClose = { if (uiState.hasChanges) showDiscardDialog = true else onClose() }
    BackHandler(enabled = uiState.hasChanges) { showDiscardDialog = true }

    CardEditContent(
        uiState = uiState,
        onClose = tryClose,
        onSave = viewModel::save,
        onTitleChange = viewModel::onTitleChange,
        onDescriptionChange = viewModel::onDescriptionChange,
        onColumnChange = viewModel::onColumnChange,
        onPriorityChange = viewModel::onPriorityChange,
        onDueDateChange = viewModel::onDueDateChange,
        onTakePhoto = onTakePhoto,
        onRemovePhoto = { viewModel.onPhotoChange(null) },
    )

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("Your changes to this card will not be saved.") },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onClose() }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { showDiscardDialog = false }) { Text("Keep editing") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardEditContent(
    uiState: CardEditUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onColumnChange: (Long) -> Unit,
    onPriorityChange: (Int) -> Unit,
    onDueDateChange: (Long?) -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (uiState.isEditMode) "Edit card" else "New card") },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                },
                actions = {
                    TextButton(onClick = onSave, enabled = !uiState.isSaving) { Text("Save") }
                },
            )
        },
    ) { innerPadding ->
        if (uiState.isLoading) return@Scaffold
        val wide = windowSizeClass().isWide
        Box(Modifier.padding(innerPadding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            // The form scrolls, so nothing is cut off in landscape or with a big font;
            // widthIn keeps it readable on wide screens instead of stretching it.
            val formModifier = Modifier
                .widthIn(max = if (wide) 1000.dp else 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp)
            if (wide) {
                // Landscape / tablet: two panes. Texts on the left, details on the right,
                // so the whole form fits on a short, wide screen.
                Row(formModifier, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TextFields(uiState, onTitleChange, onDescriptionChange, descriptionLines = 6)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        DetailFields(uiState, onSave, onColumnChange, onPriorityChange, onDueDateChange, onTakePhoto, onRemovePhoto)
                    }
                }
            } else {
                // Portrait phone: one column
                Column(formModifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TextFields(uiState, onTitleChange, onDescriptionChange, descriptionLines = 3)
                    DetailFields(uiState, onSave, onColumnChange, onPriorityChange, onDueDateChange, onTakePhoto, onRemovePhoto)
                }
            }
        }
    }
}

/** Title (required, with counter / error) and description. */
@Composable
private fun TextFields(
    uiState: CardEditUiState,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    descriptionLines: Int,
) {
    val form = uiState.form
    OutlinedTextField(
        value = form.title,
        onValueChange = onTitleChange,
        label = { Text("Title *") },
        singleLine = true,
        isError = uiState.titleError != null,
        supportingText = {
            Text(uiState.titleError ?: "${form.title.length}/$MAX_CARD_TITLE")
        },
        modifier = Modifier.fillMaxWidth().testTag("card_title_field"),
    )
    OutlinedTextField(
        value = form.description,
        onValueChange = onDescriptionChange,
        label = { Text("Description") },
        minLines = descriptionLines,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Column, due date, priority, photo and the Save button. */
@Composable
private fun DetailFields(
    uiState: CardEditUiState,
    onSave: () -> Unit,
    onColumnChange: (Long) -> Unit,
    onPriorityChange: (Int) -> Unit,
    onDueDateChange: (Long?) -> Unit,
    onTakePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
) {
    val form = uiState.form
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ColumnDropdown(uiState, onColumnChange, Modifier.weight(1f))
        DueDateField(form.dueDate, onDueDateChange, Modifier.weight(1f))
    }

    Text("Priority", style = MaterialTheme.typography.labelLarge)
    val priorities = listOf(Priority.LOW, Priority.MEDIUM, Priority.HIGH)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        priorities.forEachIndexed { index, p ->
            SegmentedButton(
                selected = form.priority == p,
                onClick = { onPriorityChange(p) },
                shape = SegmentedButtonDefaults.itemShape(index, priorities.size),
                label = { Text(Formatters.priorityLabel(p)) },
            )
        }
    }

    Text("Photo", style = MaterialTheme.typography.labelLarge)
    PhotoSection(form.photoPath, onTakePhoto, onRemovePhoto)

    Button(
        onClick = onSave,
        enabled = !uiState.isSaving,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("card_save_button"),
    ) { Text("Save") }
}

/** Material 3 exposed dropdown listing the columns of the board. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnDropdown(uiState: CardEditUiState, onColumnChange: (Long) -> Unit, modifier: Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val selected = uiState.columns.firstOrNull { it.id == uiState.form.columnId }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = selected?.title.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text("Column") },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            uiState.columns.forEach { column ->
                DropdownMenuItem(
                    text = { Text(column.title) },
                    onClick = { onColumnChange(column.id); expanded = false },
                )
            }
        }
    }
}

/** Read-only field that opens the Material 3 date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDateField(dueDate: Long?, onDueDateChange: (Long?) -> Unit, modifier: Modifier) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = dueDate?.let { Formatters.longDate(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text("Due date") },
            placeholder = { Text("None") },
            singleLine = true,
            trailingIcon = {
                Row {
                    if (dueDate != null) {
                        IconButton(onClick = { onDueDateChange(null) }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Remove due date")
                        }
                    }
                    IconButton(onClick = { showPicker = true }) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = "Pick due date")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (showPicker) {
        // On a short screen (phone landscape) the calendar grid does not fit: start with the text input mode
        val short = windowSizeClass().isShort
        val state = rememberDatePickerState(
            initialDisplayMode = if (short) DisplayMode.Input else DisplayMode.Picker,
            initialSelectedDateMillis = dueDate?.let { Formatters.localToPickerUtc(it) }
                ?: Formatters.localToPickerUtc(System.currentTimeMillis()),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onDueDateChange(Formatters.pickerUtcToLocalNoon(it)) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

/** Thumbnail of the attached photo plus "Take photo" / "Remove photo" buttons. */
@Composable
private fun PhotoSection(photoPath: String?, onTakePhoto: () -> Unit, onRemovePhoto: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.size(96.dp),
        ) {
            if (photoPath != null) {
                AsyncImage(
                    model = File(photoPath),
                    contentDescription = "Attached photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium),
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Image, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onTakePhoto) {
                Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                Text(if (photoPath == null) "  Take photo" else "  Retake")
            }
            if (photoPath != null) {
                TextButton(onClick = onRemovePhoto) { Text("Remove photo") }
            }
        }
    }
}
