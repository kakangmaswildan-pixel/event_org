package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.EventStatus
import com.example.domain.model.PaymentStatus
import com.example.domain.model.RundownStatus
import com.example.domain.model.TaskPriority
import com.example.domain.model.TaskStatus
import com.example.domain.model.UserRole
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalEoStatusColors

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(contentColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EventStatusBadge(status: EventStatus, liveModeActive: Boolean = false) {
    val sc = LocalEoStatusColors.current
    val (bg, fg, label) = when {
        liveModeActive -> Triple(sc.livePulse.copy(alpha = 0.16f), sc.livePulse, "LIVE")
        status == EventStatus.PLANNING -> Triple(sc.upcomingContainer, sc.upcoming, status.label)
        status == EventStatus.PREPARATION -> Triple(sc.delayedContainer, sc.delayed, status.label)
        status == EventStatus.LIVE -> Triple(sc.livePulse.copy(alpha = 0.16f), sc.livePulse, status.label)
        status == EventStatus.COMPLETED -> Triple(sc.completedContainer, sc.completed, status.label)
        else -> Triple(sc.skippedContainer, sc.skipped, status.label)
    }
    StatusPill(label = label, containerColor = bg, contentColor = fg, leadingDot = liveModeActive || status == EventStatus.LIVE)
}

@Composable
fun RundownStatusBadge(status: RundownStatus) {
    val sc = LocalEoStatusColors.current
    val (bg, fg) = when (status) {
        RundownStatus.UPCOMING -> sc.upcomingContainer to sc.upcoming
        RundownStatus.IN_PROGRESS -> sc.inProgressContainer to sc.inProgress
        RundownStatus.COMPLETED -> sc.completedContainer to sc.completed
        RundownStatus.DELAYED -> sc.delayedContainer to sc.delayed
        RundownStatus.SKIPPED -> sc.skippedContainer to sc.skipped
    }
    StatusPill(
        label = status.label,
        containerColor = bg,
        contentColor = fg,
        leadingDot = status == RundownStatus.IN_PROGRESS || status == RundownStatus.DELAYED
    )
}

@Composable
fun TaskStatusBadge(status: TaskStatus) {
    val sc = LocalEoStatusColors.current
    val (bg, fg) = when (status) {
        TaskStatus.TODO -> sc.skippedContainer to sc.skipped
        TaskStatus.IN_PROGRESS -> sc.inProgressContainer to sc.inProgress
        TaskStatus.DONE -> sc.completedContainer to sc.completed
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg)
}

@Composable
fun PriorityBadge(priority: TaskPriority) {
    val sc = LocalEoStatusColors.current
    val (bg, fg) = when (priority) {
        TaskPriority.LOW -> sc.skippedContainer to sc.skipped
        TaskPriority.MEDIUM -> sc.upcomingContainer to sc.upcoming
        TaskPriority.HIGH -> sc.delayedContainer to sc.delayed
        TaskPriority.URGENT -> sc.expenseContainer to sc.expense
    }
    StatusPill(label = priority.label, containerColor = bg, contentColor = fg)
}

@Composable
fun RoleBadge(role: UserRole) {
    val cs = MaterialTheme.colorScheme
    val sc = LocalEoStatusColors.current
    val (bg, fg) = when (role) {
        UserRole.OWNER -> cs.primaryContainer to cs.onPrimaryContainer
        UserRole.MANAGER -> cs.secondaryContainer to cs.onSecondaryContainer
        UserRole.FINANCE -> sc.completedContainer to sc.completed
        UserRole.STAFF -> cs.surfaceVariant to cs.onSurfaceVariant
    }
    StatusPill(label = role.label, containerColor = bg, contentColor = fg)
}

@Composable
fun PaymentStatusBadge(status: PaymentStatus) {
    val sc = LocalEoStatusColors.current
    val (bg, fg) = when (status) {
        PaymentStatus.PENDING -> sc.delayedContainer to sc.delayed
        PaymentStatus.APPROVED -> sc.inProgressContainer to sc.inProgress
        PaymentStatus.PAID -> sc.completedContainer to sc.completed
    }
    StatusPill(label = status.label, containerColor = bg, contentColor = fg)
}

@Composable
fun SyncStatusChip(
    isOnline: Boolean,
    hasPendingSync: Boolean,
    pendingCount: Int = 0
) {
    val sc = LocalEoStatusColors.current
    val (icon, text, bg, fg) = when {
        !isOnline -> Quad(
            Icons.Filled.CloudOff,
            if (pendingCount > 0) "Offline · $pendingCount Antrean" else "Offline · Lokal",
            sc.offlineWarningContainer,
            sc.offlineWarning
        )
        hasPendingSync || pendingCount > 0 -> Quad(
            Icons.Filled.Sync,
            "Menyinkronkan…",
            sc.inProgressContainer,
            sc.inProgress
        )
        else -> Quad(
            Icons.Filled.CloudDone,
            "Tersinkron",
            sc.completedContainer,
            sc.completed
        )
    }

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = text, modifier = Modifier.size(14.dp))
            Text(text = text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun EoMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    useMonoValue: Boolean = false
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = if (useMonoValue) {
                    MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono)
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EoSectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionLabel != null && onActionClick != null) {
            androidx.compose.material3.TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun EoEmptyCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(14.dp))
                action()
            }
        }
    }
}

@Composable
fun MonoTimeTag(timeRange: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = timeRange,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
