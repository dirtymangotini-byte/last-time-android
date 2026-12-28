package com.mangotini.lasttime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mangotini.lasttime.MainViewModel
import com.mangotini.lasttime.domain.HomeSection
import com.mangotini.lasttime.domain.ItemSchedule
import com.mangotini.lasttime.domain.ItemStatus
import com.mangotini.lasttime.domain.Schedule

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onOpenItem: (Long) -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val home by viewModel.home.collectAsStateWithLifecycle()
    val now by viewModel.now.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    ScreenEvents(viewModel, snackbarHostState, allowUndo = true)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "LastTime",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                modifier = Modifier.testTag("add_item_button"),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add item") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        when {
            home.loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            home.entries.isEmpty() -> {
                EmptyHome(onAdd = onAdd, modifier = Modifier.padding(innerPadding))
            }
            else -> {
                val due = home.entries.filter { it.section == HomeSection.DUE_TODAY }
                val fine = home.entries.filter { it.section == HomeSection.FINE }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding).testTag("home_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "due_header") {
                        SectionHeader(
                            title = "Due today",
                            count = due.size,
                            tag = "due_section_header",
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (due.isEmpty()) {
                        item(key = "due_empty") { SectionQuiet("Nothing is due today.") }
                    } else {
                        items(items = due, key = { "due_${it.item.id}" }) { schedule ->
                            ItemRow(
                                schedule = schedule,
                                now = now,
                                onOpen = { onOpenItem(schedule.item.id) },
                                onReset = { viewModel.resetItem(schedule.item.id) }
                            )
                        }
                    }

                    item(key = "fine_header") {
                        SectionHeader(
                            title = "Fine",
                            count = fine.size,
                            tag = "fine_section_header",
                            modifier = Modifier.padding(top = 14.dp)
                        )
                    }
                    if (fine.isEmpty()) {
                        item(key = "fine_empty") { SectionQuiet("No other items yet.") }
                    } else {
                        items(items = fine, key = { "fine_${it.item.id}" }) { schedule ->
                            ItemRow(
                                schedule = schedule,
                                now = now,
                                onOpen = { onOpenItem(schedule.item.id) },
                                onReset = { viewModel.resetItem(schedule.item.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHome(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Nothing to remember yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Add something you do from time to time. Then one tap records when you last did it.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        androidx.compose.material3.Button(
            onClick = onAdd,
            modifier = Modifier.testTag("empty_add_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Add your first item")
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int, tag: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().testTag(tag).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun SectionQuiet(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
        )
    }
}

@Composable
private fun ItemRow(
    schedule: ItemSchedule,
    now: Long,
    onOpen: () -> Unit,
    onReset: () -> Unit
) {
    val item = schedule.item
    val status = schedule.status
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().testTag("item_row_${item.id}"),
        shape = RoundedCornerShape(22.dp),
        color = statusContainerColor(status),
        border = BorderStroke(1.dp, statusOutlineColor(status))
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ItemBadge(item = item)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = Schedule.statusLabel(schedule),
                    style = MaterialTheme.typography.labelLarge,
                    color = statusContentColor(status)
                )
                Text(
                    text = Schedule.lastDoneLabel(item, now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(4.dp))
            FilledIconButton(
                onClick = onReset,
                modifier = Modifier.size(50.dp).testTag("mark_done_${item.id}"),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Mark ${item.name} done now",
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
