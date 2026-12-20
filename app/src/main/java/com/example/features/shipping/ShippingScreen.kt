package com.example.features.shipping

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.Order
import com.example.domain.PincodeRule
import com.example.lib.PincodeRuleErrors
import com.example.lib.Validators
import com.example.ui.theme.JetBrainsMono

@Composable
fun ShippingScreen(
    orders: List<Order>,
    pincodeRules: List<PincodeRule>,
    canManageShipping: Boolean,
    onAddPincodeRule: (PincodeRule) -> Unit,
    onOpenOrderDetail: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("shipping_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shipping & Pincode Rules", style = MaterialTheme.typography.headlineMedium)
                    Text("AWB courier tracking & Indian pincode COD controls", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canManageShipping) {
                    AppButton("Add Pincode", icon = Icons.Outlined.Add, onClick = { showAddDialog = true })
                }
            }
        }

        item { Text("Pincode Serviceability & COD Rules (${pincodeRules.size})", style = MaterialTheme.typography.titleLarge) }
        items(pincodeRules, key = { it.id }) { rule ->
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${rule.pincode} • ${rule.cityState}", style = MaterialTheme.typography.titleMedium)
                        Text("${rule.courierPartner} • Est. ${rule.estimatedDays} day(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(
                        label = if (rule.codAllowed) "COD + Prepaid" else "Prepaid Only",
                        tone = if (rule.codAllowed) BadgeTone.SUCCESS else BadgeTone.WARNING,
                    )
                }
            }
        }

        item { Text("Active AWB Manifests", style = MaterialTheme.typography.titleLarge) }
        val awbOrders = orders.filter { it.awbNumber != "Pending" && it.awbNumber != "Cancelled" }
        if (awbOrders.isEmpty()) {
            item { EmptyState(Icons.Outlined.LocalShipping, "No AWBs generated yet", "Generate AWBs from the Orders screen.") }
        } else {
            items(awbOrders, key = { it.id }) { order ->
                SectionCard(onClick = { onOpenOrderDetail(order.id) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("${order.id} • ${order.awbNumber}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.titleSmall)
                            Text("${order.courierName} → ${order.city} (${order.pincode})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(order.status.label, order.status.badgeTone())
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var pincode by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var days by remember { mutableStateOf("2") }
        var codAllowed by remember { mutableStateOf(true) }
        var courier by remember { mutableStateOf("BlueDart Air") }
        var errors by remember { mutableStateOf(PincodeRuleErrors()) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Indian Pincode Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(pincode, { pincode = it.take(6) }, "6-Digit Pincode", error = errors.pincode, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    AppTextField(city, { city = it }, "City, State", error = errors.city)
                    AppTextField(days, { days = it }, "Estimated Days", error = errors.estimatedDays, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    AppTextField(courier, { courier = it }, "Courier Partner")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Allow COD on this pincode", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = codAllowed, onCheckedChange = { codAllowed = it })
                    }
                }
            },
            confirmButton = {
                AppButton("Save Rule", onClick = {
                    val v = Validators.validatePincodeRule(pincode, city, days)
                    errors = v
                    if (v.isValid) {
                        onAddPincodeRule(
                            PincodeRule(
                                id = "PIN-${System.currentTimeMillis()}",
                                pincode = pincode.trim(),
                                cityState = city.trim(),
                                codAllowed = codAllowed,
                                prepaidOnly = !codAllowed,
                                estimatedDays = days.trim().toInt(),
                                courierPartner = courier.trim(),
                            ),
                        )
                        showAddDialog = false
                    }
                })
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }
}
