package com.example.features.notifications

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.AdminRoute
import com.example.domain.AlertSeverity
import com.example.domain.StoreAlert
import com.example.lib.Formatters

@Composable
fun NotificationsScreen(
    alerts: List<StoreAlert>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onNavigateRoute: (AdminRoute) -> Unit,
) {
    var unreadOnly by remember { mutableStateOf(false) }
    val filtered = remember(alerts, unreadOnly) {
        if (unreadOnly) alerts.filter { !it.isRead } else alerts
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("notifications_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Store Alerts", style = MaterialTheme.typography.headlineMedium)
                    Text("${alerts.count { !it.isRead }} unread alerts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (alerts.any { !it.isRead }) {
                    AppButton("Mark All Read", onClick = onMarkAllRead, icon = Icons.Outlined.DoneAll, variant = ButtonVariant.OUTLINE)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !unreadOnly, onClick = { unreadOnly = false }, label = { Text("All (${alerts.size})") })
                FilterChip(selected = unreadOnly, onClick = { unreadOnly = true }, label = { Text("Unread (${alerts.count { !it.isRead }})") })
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(Icons.Outlined.NotificationsNone, "All caught up", "No unread Vastraline operational alerts.")
            }
        } else {
            items(filtered, key = { it.id }) { alert ->
                val (label, tone) = when (alert.severity) {
                    AlertSeverity.LOW_STOCK -> "Low Stock" to BadgeTone.WARNING
                    AlertSeverity.RTO_SPIKE -> "RTO Spike" to BadgeTone.DANGER
                    AlertSeverity.REVIEW -> "Review" to BadgeTone.WARNING
                    AlertSeverity.PAYMENT_FAILURE -> "Settlement" to BadgeTone.INFO
                }
                SectionCard(onClick = {
                    onMarkRead(alert.id)
                    onNavigateRoute(alert.targetRoute)
                }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        StatusBadge(label, tone)
                        Text(Formatters.formatDateTime(alert.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(alert.title, style = MaterialTheme.typography.titleMedium, fontWeight = if (alert.isRead) FontWeight.Medium else FontWeight.Bold)
                    Text(alert.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
