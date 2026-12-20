package com.example.features.returns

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
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.lib.Validators
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ReturnsScreen(
    route: AdminRoute.Returns,
    returns: List<ReturnRequest>,
    inventory: List<InventoryCell>,
    canResolveReturns: Boolean,
    onUpdateQueryRoute: (AdminRoute.Returns) -> Unit,
    onResolveReturn: (String, ReturnStatus, String?, String?) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var rejectTarget by remember { mutableStateOf<ReturnRequest?>(null) }
    var rejectReason by remember { mutableStateOf("") }
    var rejectError by remember { mutableStateOf<String?>(null) }

    val filtered = remember(returns, route.statusFilter) {
        returns.filter { route.statusFilter == null || it.status == route.statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("returns_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Returns & Exchanges", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "${returns.count { it.status == ReturnStatus.PENDING }} pending review • Live exchange size stock checks",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Status Tabs: All, Pending, Approved, Rejected, Exchanged, Refunded (exact counts)
        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = route.statusFilter == null,
                    onClick = { onUpdateQueryRoute(route.copy(statusFilter = null)) },
                    label = { Text("All (${returns.size})") },
                )
                ReturnStatus.entries.forEach { st ->
                    val count = returns.count { it.status == st }
                    FilterChip(
                        selected = route.statusFilter == st,
                        onClick = { onUpdateQueryRoute(route.copy(statusFilter = if (route.statusFilter == st) null else st)) },
                        label = { Text("${st.label} ($count)") },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.AssignmentReturn,
                    title = "No return requests in this tab",
                    subtitle = "Select another status tab to view requests.",
                    actionLabel = "View All",
                    onAction = { onUpdateQueryRoute(AdminRoute.Returns()) },
                )
            }
        } else {
            items(filtered, key = { it.id }) { req ->
                val exchangeStockAvailable = remember(inventory, req) {
                    req.requestedExchangeSize?.let { exSize ->
                        inventory.filter { it.productId == req.productId && it.size.equals(exSize, ignoreCase = true) }
                            .sumOf { it.stock }
                    } ?: 0
                }

                SectionCard(modifier = Modifier.testTag("return_card_${req.id}")) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${req.id} • Order ${req.orderId}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelLarge)
                            Text("${Formatters.formatDate(req.requestedAtMillis)} • ${req.channel.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(req.status.label, req.status.badgeTone())
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("${req.productTitle} (${req.currentSize} / ${req.color})", style = MaterialTheme.typography.titleMedium)
                    Text("Customer: ${req.customerName} • Refund Mode: ${req.originalPaymentMode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Spacer(Modifier.height(8.dp))
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Reason: ${req.reason.label}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text(req.customerNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (req.reason == ReturnReason.SIZE_ISSUE && req.requestedExchangeSize != null) {
                                Text(
                                    text = "Requested Exchange Size: ${req.requestedExchangeSize} • Warehouse Stock: $exchangeStockAvailable units",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (exchangeStockAvailable > 0) semantic.success else semantic.danger,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Refund Status: ${req.refundTrackingStatus}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatInr(req.refundAmountInr), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    if (req.status == ReturnStatus.PENDING && canResolveReturns) {
                        Spacer(Modifier.height(10.dp))
                        if (req.reason == ReturnReason.SIZE_ISSUE && req.requestedExchangeSize != null) {
                            AppButton(
                                text = if (exchangeStockAvailable > 0) "Exchange to ${req.requestedExchangeSize} instead of refund" else "Size ${req.requestedExchangeSize} Out of Stock",
                                icon = Icons.Outlined.SwapHoriz,
                                enabled = exchangeStockAvailable > 0,
                                variant = ButtonVariant.SECONDARY,
                                onClick = {
                                    onResolveReturn(req.id, ReturnStatus.EXCHANGED, "Exchanged to size ${req.requestedExchangeSize}", req.requestedExchangeSize)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        // Approve (green) and Reject (red) separated with clear gap
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            AppButton(
                                text = "Reject",
                                variant = ButtonVariant.DESTRUCTIVE,
                                onClick = {
                                    rejectTarget = req
                                    rejectReason = ""
                                    rejectError = null
                                },
                                testTag = "reject_return_${req.id}",
                            )
                            Spacer(Modifier.width(16.dp))
                            AppButton(
                                text = "Approve Refund",
                                variant = ButtonVariant.APPROVE,
                                icon = Icons.Outlined.Check,
                                onClick = { onResolveReturn(req.id, ReturnStatus.APPROVED, "Approved refund to ${req.originalPaymentMode}", null) },
                                testTag = "approve_return_${req.id}",
                            )
                        }
                    } else if (req.status == ReturnStatus.APPROVED && canResolveReturns) {
                        Spacer(Modifier.height(8.dp))
                        AppButton(
                            text = "Mark Refunded (${req.originalPaymentMode})",
                            variant = ButtonVariant.APPROVE,
                            onClick = { onResolveReturn(req.id, ReturnStatus.REFUNDED, "Credited to ${req.originalPaymentMode}", null) },
                        )
                    }
                }
            }
        }
    }

    rejectTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Reject ${target.id}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide a rejection note for ${target.customerName}:", style = MaterialTheme.typography.bodyMedium)
                    AppTextField(
                        value = rejectReason,
                        onValueChange = {
                            rejectReason = it
                            rejectError = null
                        },
                        label = "Rejection Reason",
                        error = rejectError,
                        singleLine = false,
                        maxLines = 3,
                    )
                }
            },
            confirmButton = {
                AppButton(
                    text = "Confirm Reject",
                    variant = ButtonVariant.DESTRUCTIVE,
                    onClick = {
                        val err = Validators.validateRejectionReason(rejectReason)
                        if (err != null) rejectError = err
                        else {
                            onResolveReturn(target.id, ReturnStatus.REJECTED, rejectReason.trim(), null)
                            rejectTarget = null
                        }
                    },
                )
            },
            dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel") } },
        )
    }
}
