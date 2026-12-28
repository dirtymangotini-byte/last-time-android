package com.mangotini.lasttime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mangotini.lasttime.MainViewModel
import com.mangotini.lasttime.domain.Appearance
import com.mangotini.lasttime.domain.Schedule
import com.mangotini.lasttime.domain.TrackedItem

/** Add or edit an item. [itemId] is -1 (or any value <= 0) for a new item. */
@Composable
fun ItemEditScreen(
    viewModel: MainViewModel,
    itemId: Long,
    onBack: () -> Unit
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val home by viewModel.home.collectAsStateWithLifecycle()
    val editing = itemId > 0L
    val existing = if (editing) items.firstOrNull { it.id == itemId } else null

    if (editing && existing == null) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                EditTopBar(editing = true, onBack = onBack)
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!home.loading) {
                    Text(
                        text = "This item is no longer here.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    EditForm(
        existing = existing,
        editing = editing,
        onBack = onBack,
        onSave = { name, iconKey, colorKey, intervalDays, note ->
            viewModel.saveItem(
                itemId = existing?.id,
                name = name,
                iconKey = iconKey,
                colorKey = colorKey,
                intervalDays = intervalDays,
                note = note,
                onSaved = onBack
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditTopBar(editing: Boolean, onBack: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = if (editing) "Edit item" else "Add item",
                style = MaterialTheme.typography.titleLarge
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag("edit_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditForm(
    existing: TrackedItem?,
    editing: Boolean,
    onBack: () -> Unit,
    onSave: (String, String?, String?, Int?, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var repeatText by rememberSaveable { mutableStateOf(existing?.intervalDays?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var iconKey by rememberSaveable { mutableStateOf(existing?.iconKey) }
    var colorKey by rememberSaveable { mutableStateOf(existing?.colorKey) }
    var nameError by rememberSaveable { mutableStateOf(false) }
    var repeatError by rememberSaveable { mutableStateOf(false) }

    fun save() {
        val cleanName = name.trim()
        val interval = repeatText.toIntOrNull()
        nameError = cleanName.isEmpty()
        repeatError = repeatText.isNotBlank() && (interval == null || interval !in 1..Schedule.MAX_INTERVAL_DAYS)
        if (!nameError && !repeatError) {
            onSave(cleanName, iconKey, colorKey, interval, note)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { EditTopBar(editing = editing, onBack = onBack) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Button(
                        onClick = { save() },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_item_button")
                    ) {
                        Text("Save item")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("edit_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "name") {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(80)
                        nameError = false
                    },
                    modifier = Modifier.fillMaxWidth().testTag("name_field"),
                    label = { Text("Name") },
                    placeholder = { Text("Water the plants") },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text("Add a name.") }
                    } else {
                        null
                    }
                )
            }

            item(key = "repeat") {
                OutlinedTextField(
                    value = repeatText,
                    onValueChange = {
                        repeatText = it.filter { ch -> ch.isDigit() }.take(4)
                        repeatError = false
                    },
                    modifier = Modifier.fillMaxWidth().testTag("repeat_field"),
                    label = { Text("Repeat every (days)") },
                    placeholder = { Text("Optional") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = repeatError,
                    supportingText = {
                        Text(
                            if (repeatError) {
                                "Enter a number from 1 to ${Schedule.MAX_INTERVAL_DAYS}."
                            } else {
                                "Optional. Leave blank for no repeat."
                            }
                        )
                    }
                )
            }

            item(key = "note") {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(1000) },
                    modifier = Modifier.fillMaxWidth().testTag("note_field"),
                    label = { Text("Note") },
                    placeholder = { Text("Optional") },
                    minLines = 3,
                    maxLines = 6
                )
            }

            item(key = "icon_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Icon",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FilterChip(
                            selected = iconKey == null,
                            onClick = { iconKey = null },
                            label = { Text("No icon") },
                            modifier = Modifier.testTag("icon_option_none")
                        )
                        for (option in Appearance.icons) {
                            FilterChip(
                                selected = iconKey == option.key,
                                onClick = { iconKey = option.key },
                                label = { Text(option.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = iconFor(option.key),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("icon_option_${option.key}")
                            )
                        }
                    }
                }
            }

            item(key = "colour_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Colour",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FilterChip(
                            selected = colorKey == null,
                            onClick = { colorKey = null },
                            label = { Text("No colour") },
                            modifier = Modifier.testTag("colour_option_none")
                        )
                        for (option in Appearance.colors) {
                            FilterChip(
                                selected = colorKey == option.key,
                                onClick = { colorKey = option.key },
                                label = { Text(option.label) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .background(Color(option.argb), CircleShape)
                                    )
                                },
                                modifier = Modifier.testTag("colour_option_${option.key}")
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
