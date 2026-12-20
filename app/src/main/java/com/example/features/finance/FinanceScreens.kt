package com.example.features.finance

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.CouponFormErrors
import com.example.lib.Formatters
import com.example.lib.Validators
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

@Composable
fun PaymentsScreen(
    route: AdminRoute.Payments,
    settlements: List<SettlementCycle>,
    processingSettlementId: String?,
    canReleasePayouts: Boolean,
    onUpdateQueryRoute: (AdminRoute.Payments) -> Unit,
    onReleasePayout: (String) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var payoutConfirmTarget by remember { mutableStateOf<SettlementCycle?>(null) }
    var csvExport by remember { mutableStateOf<String?>(null) }

    val filtered = remember(settlements, route.statusFilter) {
        settlements.filter { route.statusFilter == null || it.status == route.statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("payments_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Payments & Settlements", style = MaterialTheme.typography.headlineMedium)
                    Text("Gross sales, commission, gateway fee, GST & net payouts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AppButton(
                    text = "Export CSV",
                    icon = Icons.Outlined.Download,
                    variant = ButtonVariant.OUTLINE,
                    onClick = {
                        val headers = listOf("ID", "Cycle", "Channel", "Payee", "Gross (INR)", "Commission", "Gateway Fee", "GST on Fees", "Net Payout (INR)", "Status", "UTR")
                        val rows = filtered.map { s ->
                            listOf(
                                s.id, s.cycleLabel, s.channel.label, s.payeeName,
                                Formatters.formatInr(s.grossSalesInr, true),
                                Formatters.formatInr(s.commissionFeeInr, true),
                                Formatters.formatInr(s.gatewayFeeInr, true),
                                Formatters.formatInr(s.gstOnFeesInr, true),
                                Formatters.formatInr(s.netPayoutInr, true),
                                s.status.label, s.utrNumber ?: "-",
                            )
                        }
                        csvExport = Formatters.buildCsv(headers, rows)
                    },
                )
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = route.statusFilter == null,
                    onClick = { onUpdateQueryRoute(route.copy(statusFilter = null)) },
                    label = { Text("All (${settlements.size})") },
                )
                SettlementStatus.entries.forEach { st ->
                    val count = settlements.count { it.status == st }
                    FilterChip(
                        selected = route.statusFilter == st,
                        onClick = { onUpdateQueryRoute(route.copy(statusFilter = if (route.statusFilter == st) null else st)) },
                        label = { Text("${st.label} ($count)") },
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { cycle ->
            val isProcessing = processingSettlementId == cycle.id
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${cycle.id} • ${cycle.channel.label}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelLarge)
                        Text(cycle.cycleLabel, style = MaterialTheme.typography.titleMedium)
                        Text(cycle.payeeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(cycle.status.label, cycle.status.badgeTone())
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = semantic.borderSubtle)
                Spacer(Modifier.height(8.dp))
                SettlementLine("Gross Sales", Formatters.formatInr(cycle.grossSalesInr, true))
                SettlementLine("Marketplace Commission", "- ${Formatters.formatInr(cycle.commissionFeeInr, true)}")
                SettlementLine("Gateway Fee", "- ${Formatters.formatInr(cycle.gatewayFeeInr, true)}")
                SettlementLine("GST on Fees (18%)", "- ${Formatters.formatInr(cycle.gstOnFeesInr, true)}")
                HorizontalDivider(color = semantic.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Net Payout", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Formatters.formatInr(cycle.netPayoutInr, true), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        if (cycle.utrNumber != null) {
                            Text("${cycle.utrNumber} • ${Formatters.formatDate(cycle.payoutDateMillis)}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (cycle.status == SettlementStatus.PROCESSING && canReleasePayouts) {
                        AppButton(
                            text = if (isProcessing) "Processing..." else "Release Payout",
                            icon = Icons.Outlined.Send,
                            variant = ButtonVariant.APPROVE,
                            enabled = !isProcessing && processingSettlementId == null,
                            loading = isProcessing,
                            onClick = { payoutConfirmTarget = cycle },
                            testTag = "release_payout_${cycle.id}",
                        )
                    }
                }
            }
        }
    }

    payoutConfirmTarget?.let { target ->
        ConfirmationDialog(
            title = "Release Payout ${target.id}?",
            message = "Transfer net payout of ${Formatters.formatInr(target.netPayoutInr, true)} to ${target.payeeName}?",
            confirmLabel = "Release ${Formatters.formatInr(target.netPayoutInr)}",
            isDestructive = false,
            onConfirm = {
                val id = target.id
                payoutConfirmTarget = null
                onReleasePayout(id)
            },
            onDismiss = { payoutConfirmTarget = null },
        )
    }

    csvExport?.let { csv ->
        CsvPreviewShareDialog("Accounting Settlements CSV", "vastra_settlements.csv", csv, { csvExport = null }, { onShowToast("CSV copied") })
    }
}

@Composable
private fun SettlementLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun CodRemittanceScreen(
    batches: List<CodRemittanceBatch>,
    canReleasePayouts: Boolean,
    onMarkCodReceived: (String) -> Unit,
) {
    val totalCollected = remember(batches) { batches.sumOf { it.collectedFromCustomersInr } }
    val totalPending = remember(batches) { batches.sumOf { it.pendingRemittanceInr } }
    val totalReceived = remember(batches) { batches.sumOf { it.receivedInr } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("cod_remittance_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("COD Remittance Tracking", style = MaterialTheme.typography.headlineMedium)
            Text("Cash collected by couriers vs remitted to Vastraline bank", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Collected", Formatters.formatInr(totalCollected), "${batches.sumOf { it.orderCount }} COD orders", true, Icons.Outlined.CurrencyRupee, modifier = Modifier.weight(1f))
                KpiCard("Pending", Formatters.formatInr(totalPending), "Received: ${Formatters.formatInr(totalReceived)}", totalPending == 0.0, Icons.Outlined.Schedule, modifier = Modifier.weight(1f))
            }
        }
        items(batches, key = { it.id }) { batch ->
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${batch.id} • ${batch.courierName}", style = MaterialTheme.typography.titleMedium)
                        Text("${batch.batchCycle} • ${batch.orderCount} orders", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(batch.status.label, batch.status.badgeTone())
                }
                Spacer(Modifier.height(8.dp))
                SettlementLine("COD Collected", Formatters.formatInr(batch.collectedFromCustomersInr, true))
                SettlementLine("Courier COD Fee", "- ${Formatters.formatInr(batch.courierFeeInr, true)}")
                SettlementLine("Pending Remittance", Formatters.formatInr(batch.pendingRemittanceInr, true))
                SettlementLine("Received in Bank", Formatters.formatInr(batch.receivedInr, true))
                if (batch.utrNumber != null) {
                    Text("UTR: ${batch.utrNumber} (${Formatters.formatDate(batch.updatedAtMillis)})", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                }
                if (batch.status == CodRemittanceStatus.PENDING && canReleasePayouts) {
                    Spacer(Modifier.height(8.dp))
                    AppButton("Mark Remittance Received", onClick = { onMarkCodReceived(batch.id) }, variant = ButtonVariant.APPROVE)
                }
            }
        }
    }
}

@Composable
fun CouponsScreen(
    coupons: List<Coupon>,
    categories: List<CategoryInfo>,
    canManageMarketing: Boolean,
    onUpsertCoupon: (Coupon) -> Unit,
    onToggleCoupon: (String) -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("coupons_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Coupons & Offers", style = MaterialTheme.typography.headlineMedium)
                    Text("${coupons.count { it.active }} active promo codes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canManageMarketing) {
                    AppButton("New Coupon", icon = Icons.Outlined.Add, onClick = { showCreate = true })
                }
            }
        }
        items(coupons, key = { it.id }) { cpn ->
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cpn.code, fontFamily = JetBrainsMono, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val desc = if (cpn.discountType == DiscountType.PERCENT) "${cpn.discountValue.toInt()}% OFF" else "${Formatters.formatInr(cpn.discountValue)} OFF"
                        Text("$desc • Min cart ${Formatters.formatInr(cpn.minCartInr)}", style = MaterialTheme.typography.bodyMedium)
                        Text("Used ${cpn.usedCount}/${cpn.usageLimit} • Valid till ${Formatters.formatDate(cpn.endDateMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Categories: ${cpn.applicableCategories.joinToString()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Switch(checked = cpn.active, enabled = canManageMarketing, onCheckedChange = { onToggleCoupon(cpn.id) })
                }
            }
        }
    }

    if (showCreate) {
        var code by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(DiscountType.PERCENT) }
        var discount by remember { mutableStateOf("15") }
        var minCart by remember { mutableStateOf("1499") }
        var limit by remember { mutableStateOf("250") }
        var selectedCats by remember { mutableStateOf(setOf("Shirts")) }
        var errors by remember { mutableStateOf(CouponFormErrors()) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Vastraline Coupon") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(code, { code = it.uppercase() }, "Coupon Code", error = errors.code)
                    AppSelectDropdown("Discount Type", type, DiscountType.entries, { it.label }, { type = it })
                    AppTextField(discount, { discount = it }, "Discount Value", error = errors.discountValue, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    AppTextField(minCart, { minCart = it }, "Minimum Cart (₹)", error = errors.minCartValue, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    AppTextField(limit, { limit = it }, "Usage Limit", error = errors.usageLimit, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    Text("Applicable Categories", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = cat.name in selectedCats,
                                onClick = { selectedCats = if (cat.name in selectedCats) selectedCats - cat.name else selectedCats + cat.name },
                                label = { Text(cat.name) },
                            )
                        }
                    }
                    if (errors.categories != null) Text(errors.categories!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                AppButton("Save Coupon", onClick = {
                    val v = Validators.validateCouponForm(code, type == DiscountType.PERCENT, discount, minCart, limit, selectedCats.size)
                    errors = v
                    if (v.isValid) {
                        val now = System.currentTimeMillis()
                        onUpsertCoupon(
                            Coupon(
                                id = "CPN-$now",
                                code = code.trim().uppercase(),
                                discountType = type,
                                discountValue = discount.trim().toDouble(),
                                minCartInr = minCart.trim().toDouble(),
                                usageLimit = limit.trim().toInt(),
                                usedCount = 0,
                                startDateMillis = now,
                                endDateMillis = now + 30L * 86_400_000L,
                                applicableCategories = selectedCats.toList(),
                                active = true,
                            ),
                        )
                        showCreate = false
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
        )
    }
}
