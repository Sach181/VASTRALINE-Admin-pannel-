package com.example.features.orders

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

@Composable
fun OrderDetailScreen(
    order: Order?,
    canManageOrders: Boolean,
    onBack: () -> Unit,
    onUpdateStatus: (OrderStatus, String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showStatusModal by remember { mutableStateOf(false) }
    var pendingConfirmStatus by remember { mutableStateOf<Pair<OrderStatus, String>?>(null) }
    var invoiceText by remember { mutableStateOf<String?>(null) }

    if (order == null) {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            EmptyState(Icons.Outlined.ShoppingBag, "Order not found", "Return to orders list.", actionLabel = "Back", onAction = onBack)
        }
        return
    }

    val semantic = LocalSemanticColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("order_detail_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to orders")
                    }
                    Column {
                        Text(order.id, fontFamily = JetBrainsMono, style = MaterialTheme.typography.headlineSmall)
                        Text("${Formatters.formatDateTime(order.createdAtMillis)} • ${order.channel.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                StatusBadge(order.status.label, order.status.badgeTone())
            }
        }

        // Timeline + Actions
        item {
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Order Timeline", style = MaterialTheme.typography.titleLarge)
                    if (canManageOrders) {
                        AppButton(
                            text = "Update Status",
                            icon = Icons.Outlined.Edit,
                            onClick = { showStatusModal = true },
                            testTag = "open_status_modal_button",
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                order.timeline.forEachIndexed { idx, ev ->
                    val isDanger = ev.stage == OrderTimelineStage.CANCELLED || ev.stage == OrderTimelineStage.RTO
                    val dotColor = if (isDanger) semantic.danger else semantic.success
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier.size(22.dp).clip(CircleShape).background(dotColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                            if (idx < order.timeline.lastIndex) {
                                Box(modifier = Modifier.width(2.dp).height(30.dp).background(semantic.borderSubtle))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.padding(bottom = 10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ev.stage.label, style = MaterialTheme.typography.titleSmall)
                                Text(Formatters.formatDateTime(ev.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(ev.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(
                        text = "Track Courier",
                        icon = Icons.Outlined.OpenInNew,
                        variant = ButtonVariant.OUTLINE,
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Track ${order.id} (${order.courierName} AWB ${order.awbNumber}): ${order.trackingUrl}")
                            }
                            context.startActivity(Intent.createChooser(share, "Courier Tracking Link"))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AppButton(
                        text = "Invoice",
                        icon = Icons.Outlined.ReceiptLong,
                        variant = ButtonVariant.SECONDARY,
                        onClick = {
                            val lines = order.items.joinToString("\n") {
                                "${it.productTitle} | Size ${it.size} | ${it.color} | Qty ${it.quantity} | GST ${it.gstRatePercent.toInt()}% | ${Formatters.formatInr(it.unitPriceInr * it.quantity, true)}"
                            }
                            invoiceText = "TAX INVOICE - VASTRA APPAREL\nOrder: ${order.id}\nDate: ${Formatters.formatDate(order.createdAtMillis)}\nCustomer: ${order.customerName} (${order.customerPhone})\nShip To: ${order.shippingAddress}, ${order.city}, ${order.state} - ${order.pincode}\n\nItems:\n$lines\n\nTotal Paid (${order.paymentType.label}): ${Formatters.formatInr(order.totalAmountInr, true)}"
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Items with Size & Color + GST
        item {
            SectionCard {
                Text("Items (${order.items.size})", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                order.items.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(color = semantic.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.productTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Size: ${item.size} • Color: ${item.color} • Qty: ${item.quantity}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "SKU: ${item.sku} • GST ${item.gstRatePercent.toInt()}% incl.",
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = Formatters.formatInr(item.unitPriceInr * item.quantity, true),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                HorizontalDivider(color = semantic.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total (${order.paymentType.label} • ${order.paymentDetail})", style = MaterialTheme.typography.titleMedium)
                    Text(Formatters.formatInr(order.totalAmountInr, true), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Customer Indian Address & Pincode
        item {
            SectionCard {
                Text("Delivery & Courier", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("${order.customerName} (${order.customerPhone})", style = MaterialTheme.typography.titleSmall)
                Text("${order.shippingAddress}, ${order.city}, ${order.state} – ${order.pincode}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Text("Courier: ${order.courierName} • AWB: ${order.awbNumber}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showStatusModal) {
        var nextStatus by remember { mutableStateOf(order.status) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showStatusModal = false },
            title = { Text("Update Status for ${order.id}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppSelectDropdown("Status", nextStatus, OrderStatus.entries, { it.label }, { nextStatus = it })
                    AppTextField(note, { note = it }, "Update Note", placeholder = "e.g. Dispatched via BlueDart", singleLine = false, maxLines = 3)
                }
            },
            confirmButton = {
                AppButton("Save", onClick = {
                    showStatusModal = false
                    if (nextStatus == OrderStatus.CANCELLED || nextStatus == OrderStatus.RTO) {
                        pendingConfirmStatus = nextStatus to note
                    } else {
                        onUpdateStatus(nextStatus, note)
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showStatusModal = false }) { Text("Cancel") } },
        )
    }

    pendingConfirmStatus?.let { (status, note) ->
        ConfirmationDialog(
            title = "Confirm ${status.label} for ${order.id}?",
            message = "Marking an order as ${status.label} triggers courier/refund notifications and cannot be undone lightly.",
            confirmLabel = "Confirm ${status.label}",
            onConfirm = {
                pendingConfirmStatus = null
                onUpdateStatus(status, note)
            },
            onDismiss = { pendingConfirmStatus = null },
        )
    }

    invoiceText?.let { txt ->
        CsvPreviewShareDialog("Tax Invoice (${order.id})", "invoice_${order.id}.txt", txt, { invoiceText = null }, { onShowToast("Invoice copied") })
    }
}
