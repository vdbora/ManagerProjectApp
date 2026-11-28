package com.example.managerproject.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.managerproject.data.local.entity.CardEntity
import com.example.managerproject.data.local.entity.Priority
import com.example.managerproject.data.model.TaskStatus
import com.example.managerproject.ui.theme.statusColors
import java.io.File

/**
 * A task card on the board. Its background uses the soft colour of its column's status
 * (To Do = red, In Progress = purple, Done = green), so the stage is visible at a glance.
 */
@Composable
fun TaskCard(
    card: CardEntity,
    status: TaskStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.statusColors.of(status)
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer),
        modifier = modifier.fillMaxWidth().testTag("card_${card.title}"),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    card.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.description.isNotBlank()) {
                    Text(
                        card.description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    card.dueDate?.let { due ->
                        DueDateLabel(due, done = status == TaskStatus.DONE)
                        Spacer(Modifier.width(12.dp))
                    }
                    PriorityLabel(card.priority)
                }
            }
            // Thumbnail of the photo taken with CameraX
            card.photoPath?.let { path ->
                Spacer(Modifier.width(8.dp))
                AsyncImage(
                    model = File(path),
                    contentDescription = "Photo attached to ${card.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.small),
                )
            }
        }
    }
}

/** "Due 22 Nov" with a calendar icon. Shown in the error colour when the task is late. */
@Composable
fun DueDateLabel(dueDate: Long, done: Boolean, modifier: Modifier = Modifier) {
    val overdue = !done && Formatters.isOverdue(dueDate)
    val color = if (overdue) MaterialTheme.colorScheme.error else LocalContentColor.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp), tint = color)
        Spacer(Modifier.width(4.dp))
        Text(
            (if (overdue) "Overdue " else "Due ") + Formatters.shortDate(dueDate),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (overdue) FontWeight.Bold else null,
            color = color,
        )
    }
}

/**
 * Priority as a dot plus a word. The word is always shown, so the meaning
 * does not depend on colour alone (accessibility).
 */
@Composable
fun PriorityLabel(priority: Int, modifier: Modifier = Modifier) {
    val dotColor = when (priority) {
        Priority.HIGH -> MaterialTheme.colorScheme.error
        Priority.LOW -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.primary
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(dotColor, CircleShape))
        Spacer(Modifier.width(4.dp))
        Text(Formatters.priorityLabel(priority), style = MaterialTheme.typography.labelMedium)
    }
}
