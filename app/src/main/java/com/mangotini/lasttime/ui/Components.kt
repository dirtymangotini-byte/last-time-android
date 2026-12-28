package com.mangotini.lasttime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mangotini.lasttime.MainViewModel
import com.mangotini.lasttime.domain.Appearance
import com.mangotini.lasttime.domain.ItemStatus
import com.mangotini.lasttime.domain.TrackedItem
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun iconFor(key: String?): ImageVector = when (key) {
    "leaf" -> Icons.Rounded.Eco
    "water" -> Icons.Rounded.WaterDrop
    "medicine" -> Icons.Rounded.Medication
    "phone" -> Icons.Rounded.Phone
    "filter" -> Icons.Rounded.Air
    "clean" -> Icons.Rounded.CleaningServices
    "pet" -> Icons.Rounded.Pets
    "car" -> Icons.Rounded.DirectionsCar
    "home" -> Icons.Rounded.Home
    "heart" -> Icons.Rounded.Favorite
    "star" -> Icons.Rounded.Star
    "note" -> Icons.Rounded.StickyNote2
    else -> Icons.Rounded.Schedule
}

fun colorFor(key: String?): Color? = Appearance.color(key)?.let { Color(it.argb) }

/** A round icon badge. Without a colour it uses the calm teal container. */
@Composable
fun ItemBadge(item: TrackedItem, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val chosen = colorFor(item.colorKey)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(chosen ?: MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = iconFor(item.iconKey),
            contentDescription = null,
            tint = if (chosen != null) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun statusContainerColor(status: ItemStatus): Color = when (status) {
    ItemStatus.OVERDUE -> MaterialTheme.colorScheme.errorContainer
    ItemStatus.DUE_TODAY -> WarningContainer
    else -> MaterialTheme.colorScheme.surface
}

@Composable
fun statusContentColor(status: ItemStatus): Color = when (status) {
    ItemStatus.OVERDUE -> MaterialTheme.colorScheme.onErrorContainer
    ItemStatus.DUE_TODAY -> Warning
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun statusOutlineColor(status: ItemStatus): Color = when (status) {
    ItemStatus.OVERDUE -> RedLine
    ItemStatus.DUE_TODAY -> WarningLine
    else -> MaterialTheme.colorScheme.outlineVariant
}

fun formatDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))

fun formatTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))

fun datesCountLabel(count: Int): String = when (count) {
    1 -> "1 past date"
    else -> "$count past dates"
}

/**
 * Collects one-off messages for the visible screen, plus reset events with an Undo action.
 * Only the screen on top is composed, so each event is shown once.
 */
@Composable
fun ScreenEvents(
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    allowUndo: Boolean
) {
    LaunchedEffect(viewModel, snackbarHostState, allowUndo) {
        launch {
            viewModel.messages.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }
        if (allowUndo) {
            launch {
                viewModel.undoEvents.collect { event ->
                    val result = snackbarHostState.showSnackbar(
                        message = "\"${event.itemName}\" reset to now.",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoReset(event.itemId, event.logId)
                    }
                }
            }
        }
    }
}
