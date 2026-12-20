package com.example.features.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.ui.theme.LocalSemanticColors

@Composable
fun DashboardScreen(
    snapshot: VastraSnapshot,
    salesRange: DateRangeFilter,
    salesPoints: List<SalesPoint>,
    onSelectSalesRange: (DateRangeFilter) -> Unit,
    onNavigateRoute: (AdminRoute) -> Unit,
) {
    val semantic = LocalSemanticColors.current

    val todaySales = remember(snapshot.orders) {
        snapshot.orders.filter { it.status != OrderStatus.CANCELLED && it.status != OrderStatus.RTO }.sumOf { it.totalAmountInr }
    }
    val prepaidCount = remember(snapshot.orders) { snapshot.orders.count { it.paymentType == PaymentType.PREPAID } }
    val codCount = remember(snapshot.orders) { snapshot.orders.count { it.paymentType == PaymentType.COD } }
    val pendingDispatch = remember(snapshot.orders) {
        snapshot.orders.count { it.status == OrderStatus.PLACED || it.status == OrderStatus.PACKED }
    }
    val openReturns = remember(snapshot.returns) { snapshot.returns.count { it.status == ReturnStatus.PENDING } }
    val lowStockCount = remember(snapshot.inventory) {
        snapshot.inventory.count { it.isLowStock || it.isOutOfStock }
    }

    val topVariant = remember(snapshot.orders) {
        val counts = mutableMapOf<String, Int>()
        snapshot.orders.flatMap { it.items }.forEach { item ->
            val key = "${item.size} • ${item.color}"
            counts[key] = (counts[key] ?: 0) + item.quantity
        }
        counts.maxByOrNull { it.value }?.key ?: "M • Navy"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("Vastraline Store Overview", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Website, Flipkart, Amazon & Meesho • Tap any KPI or alert to filter",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 6 Clickable KPI Cards (2-column on mobile, 3-column on wide)
        item {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 780.dp) 3 else 2
                val cards = listOf(
                    KpiItem(
                        title = "Today's Sales",
                        value = Formatters.formatInr(todaySales),
                        delta = "+12.4% vs yesterday",
                        positive = true,
                        icon = Icons.Outlined.CurrencyRupee,
                        route = AdminRoute.Orders(dateRange = DateRangeFilter.DAYS_7),
                    ),
                    KpiItem(
                        title = "Total Orders",
                        value = "${snapshot.orders.size}",
                        delta = "Prepaid $prepaidCount • COD $codCount",
                        positive = true,
                        icon = Icons.Outlined.ShoppingBag,
                        route = AdminRoute.Orders(),
                    ),
                    KpiItem(
                        title = "Pending Dispatch",
                        value = "$pendingDispatch",
                        delta = "Placed & Packed",
                        positive = pendingDispatch <= 3,
                        icon = Icons.Outlined.LocalShipping,
                        route = AdminRoute.Orders(statusFilter = OrderStatus.PLACED),
                    ),
                    KpiItem(
                        title = "Open Returns",
                        value = "$openReturns",
                        delta = "${snapshot.returns.size} total requests",
                        positive = openReturns <= 2,
                        icon = Icons.Outlined.AssignmentReturn,
                        route = AdminRoute.Returns(ReturnStatus.PENDING),
                    ),
                    KpiItem(
                        title = "Low-Stock SKUs",
                        value = "$lowStockCount cells",
                        delta = "Across 3 warehouses",
                        positive = lowStockCount == 0,
                        icon = Icons.Outlined.Warehouse,
                        route = AdminRoute.Inventory(lowStockOnly = true),
                    ),
                    KpiItem(
                        title = "Top Size & Color",
                        value = topVariant,
                        delta = "Highest order velocity",
                        positive = true,
                        icon = Icons.Outlined.Checkroom,
                        route = AdminRoute.Reports,
                    ),
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { kpi ->
                                KpiCard(
                                    title = kpi.title,
                                    value = kpi.value,
                                    deltaLabel = kpi.delta,
                                    deltaPositive = kpi.positive,
                                    icon = kpi.icon,
                                    onClick = { onNavigateRoute(kpi.route) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Sales Trend Chart with 7D / 30D / 90D / 1Y Toggle
        item {
            SectionCard {
                Text("Sales Trend (INR)", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Tap any point on the chart to inspect channel revenue",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DateRangeFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = salesRange == filter,
                            onClick = { onSelectSalesRange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("sales_range_${filter.name.lowercase()}"),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SalesLineChart(points = salesPoints)
            }
        }

        // Clickable Alerts Panel
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Actionable Store Alerts", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { onNavigateRoute(AdminRoute.Notifications) }) {
                        Text("All Alerts")
                    }
                }
                Spacer(Modifier.height(8.dp))
                snapshot.alerts.forEachIndexed { idx, alert ->
                    if (idx > 0) {
                        HorizontalDivider(color = semantic.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    val (label, tone) = when (alert.severity) {
                        AlertSeverity.LOW_STOCK -> "Low Stock" to BadgeTone.WARNING
                        AlertSeverity.RTO_SPIKE -> "RTO Spike" to BadgeTone.DANGER
                        AlertSeverity.REVIEW -> "Review" to BadgeTone.WARNING
                        AlertSeverity.PAYMENT_FAILURE -> "Payout" to BadgeTone.INFO
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onNavigateRoute(alert.targetRoute) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = alert.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusBadge(label = label, tone = tone)
                    }
                }
            }
        }
    }
}

private data class KpiItem(
    val title: String,
    val value: String,
    val delta: String,
    val positive: Boolean,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val route: AdminRoute,
)
