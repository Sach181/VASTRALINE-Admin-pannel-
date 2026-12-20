package com.example.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.lib.StoreSettingsErrors
import com.example.lib.Validators
import com.example.ui.theme.LocalSemanticColors

@Composable
fun StaffRolesScreen(
    staffMembers: List<StaffMember>,
    rolePermissions: Map<VastraRole, Set<PermissionKey>>,
    activeRole: VastraRole,
    canManageStaff: Boolean,
    onSelectActiveRole: (VastraRole) -> Unit,
    onUpdateStaffRole: (String, VastraRole, Boolean) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var suspendTarget by remember { mutableStateOf<StaffMember?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("staff_roles_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Staff & RBAC Roles", style = MaterialTheme.typography.headlineMedium)
            Text("Owner, Manager, Packer, Support, and Viewer permissions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            SectionCard {
                Text("Preview App Permissions As Role", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                AppSelectDropdown(
                    label = "Active Session Role",
                    selected = activeRole,
                    options = VastraRole.entries,
                    optionLabel = { "${it.label} — ${it.description}" },
                    onSelect = onSelectActiveRole,
                )
                Spacer(Modifier.height(10.dp))
                val perms = rolePermissions[activeRole] ?: emptySet()
                Text("Granted Permissions (${perms.size}/${PermissionKey.entries.size})", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                PermissionKey.entries.forEach { perm ->
                    val granted = perm in perms
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(perm.label, style = MaterialTheme.typography.bodySmall)
                        StatusBadge(if (granted) "Allowed" else "Hidden", if (granted) BadgeTone.SUCCESS else BadgeTone.NEUTRAL)
                    }
                }
            }
        }

        item { Text("Team Members (${staffMembers.size})", style = MaterialTheme.typography.titleLarge) }
        items(staffMembers, key = { it.id }) { member ->
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(member.name, style = MaterialTheme.typography.titleMedium)
                        Text("${member.email} • Active ${Formatters.formatDate(member.lastActiveMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(
                        label = if (member.active) member.role.label else "Suspended",
                        tone = if (member.active) BadgeTone.SUCCESS else BadgeTone.DANGER,
                    )
                }
                if (canManageStaff && member.role != VastraRole.OWNER) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = semantic.borderSubtle)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        AppSelectDropdown(
                            label = "Role",
                            selected = member.role,
                            options = VastraRole.entries.filter { it != VastraRole.OWNER },
                            optionLabel = { it.label },
                            onSelect = { newRole -> onUpdateStaffRole(member.id, newRole, member.active) },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(12.dp))
                        if (member.active) {
                            AppButton("Suspend", { suspendTarget = member }, variant = ButtonVariant.DESTRUCTIVE)
                        } else {
                            AppButton("Reactivate", { onUpdateStaffRole(member.id, member.role, true) }, variant = ButtonVariant.APPROVE)
                        }
                    }
                }
            }
        }
    }

    suspendTarget?.let { target ->
        ConfirmationDialog(
            title = "Suspend ${target.name}?",
            message = "Suspending revokes ${target.name}'s access to the Vastraline admin panel immediately.",
            confirmLabel = "Suspend Staff",
            onConfirm = {
                suspendTarget = null
                onUpdateStaffRole(target.id, target.role, false)
            },
            onDismiss = { suspendTarget = null },
        )
    }
}

@Composable
fun SettingsScreen(
    storeSettings: StoreSettings,
    isDarkTheme: Boolean,
    canEditSettings: Boolean,
    onSaveStoreSettings: (StoreSettings) -> Unit,
    onToggleTheme: () -> Unit,
) {
    var storeName by remember(storeSettings) { mutableStateOf(storeSettings.storeName) }
    var supportEmail by remember(storeSettings) { mutableStateOf(storeSettings.supportEmail) }
    var gstin by remember(storeSettings) { mutableStateOf(storeSettings.gstin) }
    var address by remember(storeSettings) { mutableStateOf(storeSettings.warehouseAddress) }
    var city by remember(storeSettings) { mutableStateOf(storeSettings.warehouseCity) }
    var pincode by remember(storeSettings) { mutableStateOf(storeSettings.warehousePincode) }
    var commissionText by remember(storeSettings) { mutableStateOf(storeSettings.defaultCommissionPercent.toString()) }
    var cycleDaysText by remember(storeSettings) { mutableStateOf(storeSettings.settlementCycleDays.toString()) }
    var errors by remember { mutableStateOf(StoreSettingsErrors()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Vastraline Store Settings", style = MaterialTheme.typography.headlineMedium)
            Text("Theme, GSTIN, Indian warehouse dispatch address & payout defaults", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Dark Mode", style = MaterialTheme.typography.titleSmall)
                        Text("Neutral slate dark palette", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = isDarkTheme, onCheckedChange = { onToggleTheme() }, modifier = Modifier.testTag("dark_mode_switch"))
                }
            }
        }

        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(storeName, { storeName = it }, "Store Name", error = errors.storeName, enabled = canEditSettings)
                    AppTextField(supportEmail, { supportEmail = it }, "Support Email", error = errors.supportEmail, enabled = canEditSettings, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                    AppTextField(gstin, { gstin = it.uppercase() }, "GSTIN", error = errors.gstin, enabled = canEditSettings)
                    AppTextField(address, { address = it }, "Warehouse Street Address", error = errors.addressLine, enabled = canEditSettings)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(city, { city = it }, "City", error = errors.city, enabled = canEditSettings, modifier = Modifier.weight(1f))
                        AppTextField(pincode, { pincode = it.take(6) }, "6-Digit Pincode", error = errors.pincode, enabled = canEditSettings, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTextField(commissionText, { commissionText = it }, "Marketplace Fee %", error = errors.commissionPercent, enabled = canEditSettings, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        AppTextField(cycleDaysText, { cycleDaysText = it }, "Payout Cycle (Days)", error = errors.cycleDays, enabled = canEditSettings, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    if (canEditSettings) {
                        AppButton(
                            text = "Save Store Settings",
                            icon = Icons.Outlined.Save,
                            onClick = {
                                val v = Validators.validateStoreSettings(storeName, supportEmail, gstin, address, city, pincode, commissionText, cycleDaysText)
                                errors = v
                                if (v.isValid) {
                                    onSaveStoreSettings(
                                        StoreSettings(
                                            storeName = storeName.trim(),
                                            supportEmail = supportEmail.trim(),
                                            gstin = gstin.trim().uppercase(),
                                            warehouseAddress = address.trim(),
                                            warehouseCity = city.trim(),
                                            warehousePincode = pincode.trim(),
                                            defaultCommissionPercent = commissionText.trim().toDouble(),
                                            settlementCycleDays = cycleDaysText.trim().toInt(),
                                        ),
                                    )
                                }
                            },
                            testTag = "save_store_settings_button",
                        )
                    }
                }
            }
        }
    }
}
