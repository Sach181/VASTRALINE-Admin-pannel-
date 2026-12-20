package com.example.features.orders

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.lib.SortDirection
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

private enum class OrderSortField(val label: String) {
    DATE("Date"),
    AMOUNT("Amount"),
}

@Composable
fun OrdersScreen(
    route: AdminRoute.Orders,
    orders: List<Order>,
    canManageOrders: Boolean,
    onUpdateQueryRoute: (AdminRoute.Orders) -> Unit,
    onOpenOrderDetail: (String) -> Unit,
    onBulkOrderAction: (Set<String>, OrderStatus, Boolean) -> Unit,
    onShowToast: (String) -> Unit,
) {
    var rawSearch by remember(route.search) { mutableStateOf(route.search) }
    var sortField by remember { mutableStateOf(OrderSortField.DATE) }
    var sortDirection by remember { mutableStateOf(SortDirection.DESC) }
    var pageIndex by remember { mutableIntStateOf(0) }
    val pageSize = 5
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var csvExportData by remember { mutableStateOf<String?>(null) }
    var packingSlipPreview by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rawSearch) {
        delay(200)
        if (rawSearch != route.search) {
            onUpdateQueryRoute(route.copy(search = rawSearch))
            pageIndex = 0
        }
    }

    // Apply non-status filters first so status tab counts ALWAYS match visible list results
    val baseFiltered = remember(orders, route.search, route.paymentFilter, route.channelFilter, route.dateRange) {
        val needle = route.search.trim().lowercase()
        val cutoff = route.dateRange?.let { System.currentTimeMillis() - it.days * 86_400_000L }
        orders.filter { o ->
            val matchQ = needle.isEmpty() ||
                o.id.lowercase().contains(needle) ||
                o.customerName.lowercase().contains(needle) ||
                o.pincode.contains(needle) ||
                o.items.any { it.sku.lowercase().contains(needle) }
            val matchPay = route.paymentFilter == null || o.paymentType == route.paymentFilter
            val matchChannel = route.channelFilter == null || o.channel == route.channelFilter
            val matchDate = cutoff == null || o.createdAtMillis >= cutoff
            matchQ && matchPay && matchChannel && matchDate
        }
    }

    val filteredOrders = remember(baseFiltered, route.statusFilter, sortField, sortDirection) {
        val list = baseFiltered.filter { route.statusFilter == null || it.status == route.statusFilter }
        val cmp = when (sortField) {
            OrderSortField.DATE -> compareBy<Order> { it.createdAtMillis }
            OrderSortField.AMOUNT -> compareBy<Order> { it.totalAmountInr }
        }
        if (sortDirection == SortDirection.ASC) list.sortedWith(cmp) else list.sortedWith(cmp.reversed())
    }

    val totalPages = ((filteredOrders.size - 1).coerceAtLeast(0) / pageSize) + 1
    val safePage = pageIndex.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val pagedOrders = remember(filteredOrders, safePage) { filteredOrders.drop(safePage * pageSize).take(pageSize) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("orders_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Orders", style = MaterialTheme.typography.headlineMedium)
                    Text("${filteredOrders.size} orders across Website & Marketplaces", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AppButton(
                    text = "Export CSV",
                    icon = Icons.Outlined.Download,
                    variant = ButtonVariant.OUTLINE,
                    onClick = {
                        val headers = listOf("Order ID", "Date", "Customer", "Pincode", "Channel", "Payment", "Status", "Total (INR)", "AWB")
                        val rows = filteredOrders.map { o ->
                            listOf(
                                o.id, Formatters.formatDate(o.createdAtMillis), o.customerName, o.pincode,
                                o.channel.label, o.paymentType.label, o.status.label,
                                Formatters.formatInr(o.totalAmountInr, includeDecimals = true), o.awbNumber,
                            )
                        }
                        csvExportData = Formatters.buildCsv(headers, rows)
                    },
                )
            }
        }

        // All 7 Status Tabs + Search + Channel/Payment/Date filters
        item {
            SectionCard {
                AppSearchField(
                    query = rawSearch,
                    onQueryChange = { rawSearch = it },
                    placeholder = "Search order ID, customer, SKU, or pincode...",
                    testTag = "orders_search_input",
                )
                Spacer(Modifier.height(10.dp))

                // Status Tabs including EVERY status (exact matching counts)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = route.statusFilter == null,
                        onClick = {
                            pageIndex = 0
                            onUpdateQueryRoute(route.copy(statusFilter = null))
                        },
                        label = { Text("All (${baseFiltered.size})") },
                    )
                    OrderStatus.entries.forEach { st ->
                        val count = baseFiltered.count { it.status == st }
                        FilterChip(
                            selected = route.statusFilter == st,
                            onClick = {
                                pageIndex = 0
                                onUpdateQueryRoute(route.copy(statusFilter = if (route.statusFilter == st) null else st))
                            },
                            label = { Text("${st.label} ($count)") },
                            modifier = Modifier.testTag("order_status_tab_${st.name.lowercase()}"),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSelectDropdown(
                        label = "Payment",
                        selected = route.paymentFilter,
                        options = listOf<PaymentType?>(null) + PaymentType.entries,
                        optionLabel = { it?.label ?: "All" },
                        onSelect = {
                            pageIndex = 0
                            onUpdateQueryRoute(route.copy(paymentFilter = it))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AppSelectDropdown(
                        label = "Channel",
                        selected = route.channelFilter,
                        options = listOf<SalesChannel?>(null) + SalesChannel.entries,
                        optionLabel = { it?.label ?: "All" },
                        onSelect = {
                            pageIndex = 0
                            onUpdateQueryRoute(route.copy(channelFilter = it))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AppSelectDropdown(
                        label = "Date",
                        selected = route.dateRange,
                        options = listOf<DateRangeFilter?>(null) + DateRangeFilter.entries,
                        optionLabel = { it?.label ?: "All" },
                        onSelect = {
                            pageIndex = 0
                            onUpdateQueryRoute(route.copy(dateRange = it))
                        },
                        modifier = Modifier.weight(0.9f),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrderSortField.entries.forEach { field ->
                            AssistChip(
                                onClick = {
                                    if (sortField == field) {
                                        sortDirection = if (sortDirection == SortDirection.DESC) SortDirection.ASC else SortDirection.DESC
                                    } else {
                                        sortField = field
                                        sortDirection = SortDirection.DESC
                                    }
                                },
                                label = {
                                    val arrow = if (sortField == field) (if (sortDirection == SortDirection.DESC) " ↓" else " ↑") else ""
                                    Text("Sort: ${field.label}$arrow")
                                },
                            )
                        }
                    }
                    if (route.statusFilter != null || route.paymentFilter != null || route.channelFilter != null || route.dateRange != null || rawSearch.isNotEmpty()) {
                        TextButton(onClick = {
                            rawSearch = ""
                            pageIndex = 0
                            onUpdateQueryRoute(AdminRoute.Orders())
                        }) { Text("Reset") }
                    }
                }
            }
        }

        // Bulk Select Actions
        if (selectedIds.isNotEmpty() && canManageOrders) {
            item {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${selectedIds.size} orders selected", style = MaterialTheme.typography.titleSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppButton("Mark Packed", {
                                onBulkOrderAction(selectedIds, OrderStatus.PACKED, false)
                                selectedIds = emptySet()
                            }, variant = ButtonVariant.PRIMARY)
                            AppButton("Generate AWB", {
                                onBulkOrderAction(selectedIds, OrderStatus.PACKED, true)
                                selectedIds = emptySet()
                            }, variant = ButtonVariant.SECONDARY)
                            AppButton("Print Packing Slip", {
                                val slips = orders.filter { it.id in selectedIds }.joinToString("\n---\n") { o ->
                                    "PACKING SLIP: ${o.id} (${o.channel.label})\nTo: ${o.customerName}, ${o.shippingAddress}, ${o.city} - ${o.pincode}\nItems: ${o.items.joinToString { "${it.sku} (${it.size}/${it.color}) x${it.quantity}" }}\nPayment: ${o.paymentType.label} (${Formatters.formatInr(o.totalAmountInr)})"
                                }
                                packingSlipPreview = slips
                            }, variant = ButtonVariant.OUTLINE)
                        }
                    }
                }
            }
        }

        if (pagedOrders.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.ShoppingBag,
                    title = "No orders match filters",
                    subtitle = "Clear channel, status, or search filters to view orders.",
                    actionLabel = "Reset Filters",
                    onAction = {
                        rawSearch = ""
                        onUpdateQueryRoute(AdminRoute.Orders())
                    },
                )
            }
        } else {
            items(pagedOrders, key = { it.id }) { order ->
                val checked = order.id in selectedIds
                SectionCard(onClick = { onOpenOrderDetail(order.id) }, modifier = Modifier.testTag("order_row_${order.id}")) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (canManageOrders) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isOn -> selectedIds = if (isOn) selectedIds + order.id else selectedIds - order.id },
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(order.id, fontFamily = JetBrainsMono, style = MaterialTheme.typography.titleSmall)
                                    StatusBadge(order.channel.label, order.channel.badgeTone())
                                }
                                StatusBadge(order.status.label, order.status.badgeTone())
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${order.customerName} • ${order.city} (${order.pincode})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = order.items.joinToString { "${it.size} / ${it.color} × ${it.quantity} • ${it.productTitle}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${Formatters.formatDate(order.createdAtMillis)} • ${order.paymentType.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = Formatters.formatInr(order.totalAmountInr),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Page ${safePage + 1} of $totalPages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton("Prev", { pageIndex = (safePage - 1).coerceAtLeast(0) }, variant = ButtonVariant.OUTLINE, enabled = safePage > 0)
                        AppButton("Next", { pageIndex = safePage + 1 }, variant = ButtonVariant.OUTLINE, enabled = safePage < totalPages - 1)
                    }
                }
            }
        }
    }

    csvExportData?.let { csv ->
        CsvPreviewShareDialog("Orders CSV Export", "vastra_orders.csv", csv, { csvExportData = null }, { onShowToast("Orders CSV copied") })
    }

    packingSlipPreview?.let { slips ->
        CsvPreviewShareDialog("Packing Slips Ready", "vastra_packing_slips.txt", slips, { packingSlipPreview = null }, { onShowToast("Packing slip copied") })
    }
}
