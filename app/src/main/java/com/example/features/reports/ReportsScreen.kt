package com.example.features.reports

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.OrderStatus
import com.example.domain.VastraSnapshot
import com.example.lib.Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

private enum class VastraReportType(val label: String, val filename: String) {
    SALES_BY_PRODUCT("Sales by Product", "vastra_sales_by_product.csv"),
    SIZE_WISE_SALES("Size-wise Sales", "vastra_size_wise_sales.csv"),
    COLOR_WISE_SALES("Color-wise Sales", "vastra_color_wise_sales.csv"),
    RETURN_RATE("Return Rate by Product", "vastra_return_rate_by_product.csv"),
    CHANNEL_SALES("Channel-wise Sales", "vastra_channel_wise_sales.csv"),
    RTO_BY_PINCODE("RTO by Pincode", "vastra_rto_by_pincode.csv"),
}

private enum class ReportDatePreset(val label: String, val days: Int) {
    D7("7D", 7),
    D30("30D", 30),
    D90("90D", 90),
    Y1("1Y", 365),
    CUSTOM("Custom", 1),
}

@Composable
fun ReportsScreen(
    snapshot: VastraSnapshot,
    onShowToast: (String) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var reportType by remember { mutableStateOf(VastraReportType.SALES_BY_PRODUCT) }
    var preset by remember { mutableStateOf(ReportDatePreset.D30) }
    var customDaysText by remember { mutableStateOf("1") } // 1 day custom can yield empty state to demonstrate Expand Range!
    var csvData by remember { mutableStateOf<String?>(null) }

    val activeDays = if (preset == ReportDatePreset.CUSTOM) {
        (customDaysText.toIntOrNull() ?: 1).coerceIn(0, 3650)
    } else {
        preset.days
    }
    val cutoff = System.currentTimeMillis() - activeDays * 86_400_000L

    val (headers, rows) = remember(reportType, activeDays, snapshot) {
        val ordersInWindow = snapshot.orders.filter { it.createdAtMillis >= cutoff }
        when (reportType) {
            VastraReportType.SALES_BY_PRODUCT -> {
                val grouped = ordersInWindow.flatMap { it.items }.groupBy { it.productTitle }
                val h = listOf("Product", "Units Sold", "Revenue (INR)")
                val r = grouped.map { (title, items) ->
                    listOf(title, items.sumOf { it.quantity }.toString(), Formatters.formatInr(items.sumOf { it.unitPriceInr * it.quantity }, true))
                }
                h to r
            }
            VastraReportType.SIZE_WISE_SALES -> {
                val grouped = ordersInWindow.flatMap { it.items }.groupBy { it.size }
                val h = listOf("Size", "Units Sold", "Gross Revenue (INR)")
                val r = grouped.map { (sz, items) ->
                    listOf(sz, items.sumOf { it.quantity }.toString(), Formatters.formatInr(items.sumOf { it.unitPriceInr * it.quantity }, true))
                }
                h to r
            }
            VastraReportType.COLOR_WISE_SALES -> {
                val grouped = ordersInWindow.flatMap { it.items }.groupBy { it.color }
                val h = listOf("Color", "Units Sold", "Gross Revenue (INR)")
                val r = grouped.map { (color, items) ->
                    listOf(color, items.sumOf { it.quantity }.toString(), Formatters.formatInr(items.sumOf { it.unitPriceInr * it.quantity }, true))
                }
                h to r
            }
            VastraReportType.RETURN_RATE -> {
                val returnsInWindow = snapshot.returns.filter { it.requestedAtMillis >= cutoff }
                val grouped = ordersInWindow.flatMap { it.items }.groupBy { it.productTitle }
                val h = listOf("Product", "Orders", "Returns", "Return Rate")
                val r = grouped.map { (title, items) ->
                    val sold = items.sumOf { it.quantity }.coerceAtLeast(1)
                    val retCount = returnsInWindow.count { it.productTitle == title }
                    val rate = ((retCount.toDouble() / sold) * 100.0)
                    listOf(title, sold.toString(), retCount.toString(), "${String.format("%.1f", rate)}%")
                }
                h to r
            }
            VastraReportType.CHANNEL_SALES -> {
                val grouped = ordersInWindow.groupBy { it.channel.label }
                val h = listOf("Channel", "Orders", "Prepaid", "COD", "Total (INR)")
                val r = grouped.map { (ch, list) ->
                    listOf(
                        ch,
                        list.size.toString(),
                        list.count { it.paymentType.name == "PREPAID" }.toString(),
                        list.count { it.paymentType.name == "COD" }.toString(),
                        Formatters.formatInr(list.sumOf { it.totalAmountInr }, true),
                    )
                }
                h to r
            }
            VastraReportType.RTO_BY_PINCODE -> {
                val grouped = ordersInWindow.groupBy { "${it.pincode} (${it.city})" }
                val h = listOf("Pincode", "Total Orders", "RTO Orders", "RTO %")
                val r = grouped.map { (pin, list) ->
                    val rtoCount = list.count { it.status == OrderStatus.RTO }
                    val pct = (rtoCount.toDouble() / list.size.coerceAtLeast(1)) * 100.0
                    listOf(pin, list.size.toString(), rtoCount.toString(), "${String.format("%.1f", pct)}%")
                }
                h to r
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Vastraline Reports", style = MaterialTheme.typography.headlineMedium)
                    Text("Apparel sales, size/color mix, channel & RTO analytics", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AppButton(
                    text = "Export CSV",
                    icon = Icons.Outlined.Download,
                    enabled = rows.isNotEmpty(),
                    onClick = { csvData = Formatters.buildCsv(headers, rows) },
                )
            }
        }

        item {
            SectionCard {
                Text("Report Type", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VastraReportType.entries.forEach { type ->
                        FilterChip(
                            selected = reportType == type,
                            onClick = { reportType = type },
                            label = { Text(type.label) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Date Range Preset", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportDatePreset.entries.forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = { preset = p },
                            label = { Text(p.label) },
                        )
                    }
                }
                if (preset == ReportDatePreset.CUSTOM) {
                    Spacer(Modifier.height(8.dp))
                    AppTextField(
                        value = customDaysText,
                        onValueChange = { customDaysText = it },
                        label = "Lookback Days (try 0 for empty state)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
        }

        if (rows.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Assessment,
                    title = "No report data in selected range",
                    subtitle = "Expand the date window to include recent orders and returns.",
                    actionLabel = "Expand range",
                    onAction = { preset = ReportDatePreset.D90 },
                )
            }
        } else {
            item {
                SectionCard {
                    Text("${reportType.label} (${rows.size} rows)", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        Column {
                            Row(modifier = Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                headers.forEach { h ->
                                    Text(h, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.width(140.dp))
                                }
                            }
                            HorizontalDivider(color = semantic.borderSubtle)
                            rows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = semantic.borderSubtle.copy(alpha = 0.5f))
                                Row(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    row.forEachIndexed { colIdx, cell ->
                                        Text(
                                            text = cell,
                                            fontFamily = if (colIdx > 0) JetBrainsMono else null,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.width(140.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    csvData?.let { csv ->
        CsvPreviewShareDialog(reportType.label, reportType.filename, csv, { csvData = null }, { onShowToast("Report CSV copied") })
    }
}
