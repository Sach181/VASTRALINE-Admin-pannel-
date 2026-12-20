package com.example.features.inventory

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
import com.example.domain.AdminRoute
import com.example.domain.InventoryAuditEntry
import com.example.domain.InventoryCell
import com.example.lib.CsvStockImportRow
import com.example.lib.Formatters
import com.example.lib.Validators
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

@Composable
fun InventoryScreen(
    route: AdminRoute.Inventory,
    inventory: List<InventoryCell>,
    auditLog: List<InventoryAuditEntry>,
    canManageInventory: Boolean,
    onUpdateQueryRoute: (AdminRoute.Inventory) -> Unit,
    onUpdateCellStock: (String, Int) -> Unit,
    onApplyCsvImport: (List<CsvStockImportRow>) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val warehouses = remember(inventory) { inventory.map { it.warehouse }.distinct().sorted() }
    val draftQty = remember(inventory) { mutableStateMapOf<String, String>() }
    var showCsvImportModal by remember { mutableStateOf(false) }

    val baseFiltered = remember(inventory, route.warehouseFilter) {
        inventory.filter { route.warehouseFilter == null || it.warehouse == route.warehouseFilter }
    }
    val filtered = remember(baseFiltered, route.lowStockOnly) {
        if (route.lowStockOnly) baseFiltered.filter { it.isLowStock || it.isOutOfStock } else baseFiltered
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("inventory_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Inventory Matrix", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${baseFiltered.count { it.isLowStock }} low • ${baseFiltered.count { it.isOutOfStock }} out of stock",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (canManageInventory) {
                    AppButton(
                        text = "CSV Import",
                        icon = Icons.Outlined.UploadFile,
                        variant = ButtonVariant.OUTLINE,
                        onClick = { showCsvImportModal = true },
                        testTag = "open_csv_import_button",
                    )
                }
            }
        }

        // Warehouse & Low-Stock Filter Chips (counts match visible list)
        item {
            SectionCard {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = route.warehouseFilter == null,
                        onClick = { onUpdateQueryRoute(route.copy(warehouseFilter = null)) },
                        label = { Text("All FCs (${inventory.size})") },
                    )
                    warehouses.forEach { wh ->
                        val count = inventory.count { it.warehouse == wh }
                        FilterChip(
                            selected = route.warehouseFilter == wh,
                            onClick = { onUpdateQueryRoute(route.copy(warehouseFilter = if (route.warehouseFilter == wh) null else wh)) },
                            label = { Text("$wh ($count)") },
                        )
                    }
                    val lowCount = baseFiltered.count { it.isLowStock || it.isOutOfStock }
                    FilterChip(
                        selected = route.lowStockOnly,
                        onClick = { onUpdateQueryRoute(route.copy(lowStockOnly = !route.lowStockOnly)) },
                        label = { Text("Low / Out ($lowCount)") },
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Warehouse,
                    title = "No matching inventory cells",
                    subtitle = "All apparel SKUs in this warehouse are healthy.",
                    actionLabel = "Show All Cells",
                    onAction = { onUpdateQueryRoute(AdminRoute.Inventory()) },
                )
            }
        } else {
            items(filtered, key = { it.id }) { cell ->
                val textVal = draftQty[cell.id] ?: cell.stock.toString()
                val err = if (cell.id in draftQty) Validators.validateStockQuantity(textVal) else null
                val parsed = textVal.trim().toIntOrNull()
                val dirty = err == null && parsed != null && parsed != cell.stock

                val (badgeLabel, tone) = when {
                    cell.isOutOfStock -> "Out of Stock" to BadgeTone.DANGER
                    cell.isLowStock -> "Low (≤${cell.lowStockThreshold})" to BadgeTone.WARNING
                    else -> "Healthy" to BadgeTone.SUCCESS
                }

                SectionCard(modifier = Modifier.testTag("inventory_cell_${cell.id}")) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${cell.productTitle} (${cell.size} / ${cell.color})", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${cell.sku} • ${cell.warehouse}",
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusBadge(badgeLabel, tone)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Size ${cell.size} reorder threshold: ${cell.lowStockThreshold}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Updated ${Formatters.formatDate(cell.updatedAtMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextField(
                                value = textVal,
                                onValueChange = { draftQty[cell.id] = it },
                                label = "Stock",
                                error = err,
                                enabled = canManageInventory,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(98.dp),
                            )
                            if (dirty && canManageInventory && parsed != null) {
                                AppButton(
                                    text = "Save",
                                    onClick = {
                                        onUpdateCellStock(cell.id, parsed)
                                        draftQty.remove(cell.id)
                                    },
                                    variant = ButtonVariant.PRIMARY,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Audit Log Panel
        item {
            SectionCard {
                Text("Stock Change Audit Log", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                if (auditLog.isEmpty()) {
                    Text("No stock edits recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    auditLog.take(8).forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = semantic.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${entry.sku} (${entry.warehouse})", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelMedium)
                                Text("${entry.changedBy} • ${entry.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("${entry.fromStock} → ${entry.toStock}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                Text(Formatters.formatDateTime(entry.timestampMillis), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCsvImportModal) {
        CsvStockImportDialog(
            onDismiss = { showCsvImportModal = false },
            onApply = { validRows ->
                showCsvImportModal = false
                onApplyCsvImport(validRows)
            },
        )
    }
}

@Composable
private fun CsvStockImportDialog(
    onDismiss: () -> Unit,
    onApply: (List<CsvStockImportRow>) -> Unit,
) {
    var csvInput by remember {
        mutableStateOf(
            "sku,size,warehouse,quantity\n" +
                "VST-LIN-101-L-SKY,L,Bengaluru FC,16\n" +
                "VST-LIN-101-XXL-SKY,XXL,Bengaluru FC,8\n" +
                "VST-OXF-204-L-NVY,L,Delhi NCR Hub,-2",
        )
    }
    val parsedRows = remember(csvInput) { Formatters.parseStockImportCsv(csvInput) }
    val validCount = parsedRows.count { it.error == null }
    val errorCount = parsedRows.count { it.error != null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Warehouse Stock CSV") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppTextField(
                    value = csvInput,
                    onValueChange = { csvInput = it },
                    label = "CSV Rows (sku,size,warehouse,quantity)",
                    singleLine = false,
                    maxLines = 6,
                )
                Text("Preview: $validCount valid, $errorCount errors", style = MaterialTheme.typography.titleSmall)
                parsedRows.forEach { row ->
                    val semantic = LocalSemanticColors.current
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "L${row.lineNumber}: ${row.sku} (${row.warehouse}) = ${row.quantity ?: "-"}",
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = row.error ?: "OK",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.error != null) semantic.danger else semantic.success,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppButton(
                text = "Apply $validCount Valid Rows",
                enabled = validCount > 0,
                onClick = { onApply(parsedRows.filter { it.error == null }) },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
