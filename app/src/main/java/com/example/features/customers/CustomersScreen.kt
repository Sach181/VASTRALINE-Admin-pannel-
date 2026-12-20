package com.example.features.customers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.CustomerProfile
import com.example.domain.Order
import com.example.lib.Formatters
import com.example.ui.theme.JetBrainsMono

@Composable
fun CustomerDetailScreen(
    customer: CustomerProfile?,
    orders: List<Order>,
    onBack: () -> Unit,
    onOpenOrderDetail: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    if (customer == null) {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyState(
                icon = Icons.Outlined.Person,
                title = "Customer not found",
                subtitle = "The requested Vastraline customer profile is unavailable.",
                actionLabel = "Back",
                onAction = onBack,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("customer_detail_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text(customer.name, style = MaterialTheme.typography.headlineSmall)
                    Text(customer.id, fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            SectionCard {
                Text("Indian Delivery & Contact Info", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("Email: ${customer.email}", style = MaterialTheme.typography.bodyMedium)
                Text("Phone: ${customer.phone}", style = MaterialTheme.typography.bodyMedium)
                Text("Address: ${customer.addressLine}, ${customer.city}, ${customer.state} – ${customer.pincode}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${orders.size} Orders • Lifetime Value: ${Formatters.formatInr(orders.sumOf { it.totalAmountInr })}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item { Text("Order History", style = MaterialTheme.typography.titleLarge) }
        if (orders.isEmpty()) {
            item {
                EmptyState(Icons.Outlined.ShoppingBag, "No orders yet", "Customer order history will appear here.")
            }
        } else {
            items(orders, key = { it.id }) { order ->
                SectionCard(onClick = { onOpenOrderDetail(order.id) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${order.id} • ${order.channel.label}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.titleSmall)
                            Text(Formatters.formatDate(order.createdAtMillis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Formatters.formatInr(order.totalAmountInr), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            StatusBadge(order.status.label, order.status.badgeTone())
                        }
                    }
                }
            }
        }
    }
}
