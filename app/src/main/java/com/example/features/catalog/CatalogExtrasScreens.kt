package com.example.features.catalog

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors

@Composable
fun CategoriesScreen(
    categories: List<CategoryInfo>,
    products: List<ApparelProduct>,
    onOpenCategoryProducts: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("categories_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Apparel Categories", style = MaterialTheme.typography.headlineMedium)
            Text("Default HSN codes and live SKU counts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(categories, key = { it.id }) { cat ->
            val count = products.count { it.category == cat.name }
            SectionCard(onClick = { onOpenCategoryProducts(cat.name) }) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cat.name, style = MaterialTheme.typography.titleMedium)
                        Text(cat.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        StatusBadge("$count SKUs", BadgeTone.INFO)
                        Spacer(Modifier.height(4.dp))
                        Text("HSN ${cat.hsnDefault}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun CollectionsScreen(
    collections: List<CollectionInfo>,
    products: List<ApparelProduct>,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("collections_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Seasonal Collections", style = MaterialTheme.typography.headlineMedium)
            Text("Curated shirt and menswear drops", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(collections, key = { it.id }) { col ->
            val count = products.count { it.collection == col.name }
            SectionCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(col.name, style = MaterialTheme.typography.titleMedium)
                        Text("Season: ${col.seasonTag} • $count listings", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge(if (col.active) "Active" else "Archived", if (col.active) BadgeTone.SUCCESS else BadgeTone.NEUTRAL)
                }
            }
        }
    }
}

@Composable
fun SizeChartsScreen(
    route: AdminRoute.SizeCharts,
    categories: List<CategoryInfo>,
    sizeCharts: List<SizeChart>,
    canManageCatalog: Boolean,
    onSelectCategory: (AdminRoute.SizeCharts) -> Unit,
    onSaveSizeChart: (SizeChart) -> Unit,
) {
    var useInches by remember { mutableStateOf(false) }
    val chart = sizeCharts.firstOrNull { it.category == route.selectedCategory }
    var editingRows by remember(chart, route.selectedCategory) {
        mutableStateOf(chart?.rows ?: emptyList())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("size_charts_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Size Chart Editor", style = MaterialTheme.typography.headlineMedium)
                    Text("Chest, waist, length & shoulder measurements", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilterChip(
                    selected = useInches,
                    onClick = { useInches = !useInches },
                    label = { Text(if (useInches) "Unit: Inches" else "Unit: cm") },
                )
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = route.selectedCategory == cat.name,
                        onClick = { onSelectCategory(AdminRoute.SizeCharts(cat.name)) },
                        label = { Text(cat.name) },
                    )
                }
            }
        }

        if (editingRows.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Straighten,
                    title = "No size chart for ${route.selectedCategory}",
                    subtitle = "Create a standard S–XL measurement template to prevent size-related returns.",
                    actionLabel = if (canManageCatalog) "Create Default Chart" else null,
                    onAction = if (canManageCatalog) {
                        {
                            editingRows = listOf(
                                SizeChartMeasurementRow("S", 82.0, 76.0, 99.0, 42.0),
                                SizeChartMeasurementRow("M", 86.0, 81.0, 101.0, 44.0),
                                SizeChartMeasurementRow("L", 91.0, 86.0, 103.0, 46.0),
                            )
                        }
                    } else null,
                )
            }
        } else {
            item {
                SectionCard {
                    Text("${route.selectedCategory} Measurements (${if (useInches) "in" else "cm"})", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    editingRows.forEachIndexed { idx, row ->
                        val fmt: (Double) -> String = { cm ->
                            if (useInches) Formatters.cmToInches(cm).toString() else cm.toInt().toString()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(row.size, fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, modifier = Modifier.width(38.dp))
                            AppTextField(
                                value = fmt(row.chestCm),
                                onValueChange = { v ->
                                    v.toDoubleOrNull()?.let { num ->
                                        val cm = if (useInches) num * 2.54 else num
                                        editingRows = editingRows.toMutableList().apply { this[idx] = row.copy(chestCm = cm) }
                                    }
                                },
                                label = "Chest",
                                enabled = canManageCatalog,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            AppTextField(
                                value = fmt(row.waistCm),
                                onValueChange = { v ->
                                    v.toDoubleOrNull()?.let { num ->
                                        val cm = if (useInches) num * 2.54 else num
                                        editingRows = editingRows.toMutableList().apply { this[idx] = row.copy(waistCm = cm) }
                                    }
                                },
                                label = "Waist",
                                enabled = canManageCatalog,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            AppTextField(
                                value = fmt(row.lengthCm),
                                onValueChange = { v ->
                                    v.toDoubleOrNull()?.let { num ->
                                        val cm = if (useInches) num * 2.54 else num
                                        editingRows = editingRows.toMutableList().apply { this[idx] = row.copy(lengthCm = cm) }
                                    }
                                },
                                label = "Length",
                                enabled = canManageCatalog,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (canManageCatalog) {
                        Spacer(Modifier.height(10.dp))
                        AppButton(
                            text = "Save ${route.selectedCategory} Chart",
                            icon = Icons.Outlined.Save,
                            onClick = { onSaveSizeChart(SizeChart(route.selectedCategory, editingRows)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReviewsScreen(
    route: AdminRoute.Reviews,
    reviews: List<ProductReview>,
    canModerate: Boolean,
    onUpdateQueryRoute: (AdminRoute.Reviews) -> Unit,
    onUpdateReview: (String, ReviewStatus?, String?) -> Unit,
    onDeleteReview: (String) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var replyTarget by remember { mutableStateOf<ProductReview?>(null) }
    var replyText by remember { mutableStateOf("") }
    var confirmAction by remember { mutableStateOf<Pair<ProductReview, Boolean>?>(null) } // true=delete, false=hide

    val filtered = remember(reviews, route.statusFilter) {
        reviews.filter { route.statusFilter == null || it.status == route.statusFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("reviews_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Customer Reviews", style = MaterialTheme.typography.headlineMedium)
            Text("${reviews.count { it.status == ReviewStatus.PENDING }} pending moderation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = route.statusFilter == null,
                    onClick = { onUpdateQueryRoute(route.copy(statusFilter = null)) },
                    label = { Text("All (${reviews.size})") },
                )
                ReviewStatus.entries.forEach { st ->
                    val count = reviews.count { it.status == st }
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
                EmptyState(icon = Icons.Outlined.Reviews, title = "No reviews in this tab", subtitle = "Customer product reviews appear here.")
            }
        } else {
            items(filtered, key = { it.id }) { rev ->
                SectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rev.productTitle, style = MaterialTheme.typography.titleSmall)
                            Text("${rev.customerName} • ${Formatters.formatDate(rev.createdAtMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(rev.status.label, rev.status.badgeTone())
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(rev.rating) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(16.dp))
                        }
                        if (rev.verifiedBuyer) {
                            StatusBadge("Verified Buyer", BadgeTone.SUCCESS)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                    if (rev.photoRes != null) {
                        Spacer(Modifier.height(8.dp))
                        Image(
                            painter = painterResource(id = rev.photoRes),
                            contentDescription = "Customer review photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(72.dp).clip(MaterialTheme.shapes.small),
                        )
                    }
                    if (!rev.reply.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                            Text("Vastraline Reply: ${rev.reply}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                    if (canModerate) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AppButton("Approve", { onUpdateReview(rev.id, ReviewStatus.APPROVED, null) }, variant = ButtonVariant.APPROVE)
                            AppButton("Reply", {
                                replyTarget = rev
                                replyText = rev.reply ?: ""
                            }, variant = ButtonVariant.OUTLINE)
                            Spacer(Modifier.width(4.dp))
                            AppButton("Hide", { confirmAction = rev to false }, variant = ButtonVariant.DESTRUCTIVE)
                            AppButton("Delete", { confirmAction = rev to true }, variant = ButtonVariant.DESTRUCTIVE)
                        }
                    }
                }
            }
        }
    }

    replyTarget?.let { rev ->
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("Reply to ${rev.customerName}") },
            text = {
                AppTextField(replyText, { replyText = it }, "Public Response", singleLine = false, maxLines = 4)
            },
            confirmButton = {
                AppButton("Post Reply", onClick = {
                    if (replyText.isNotBlank()) {
                        onUpdateReview(rev.id, null, replyText.trim())
                        replyTarget = null
                    }
                })
            },
            dismissButton = { TextButton(onClick = { replyTarget = null }) { Text("Cancel") } },
        )
    }

    confirmAction?.let { (rev, isDelete) ->
        ConfirmationDialog(
            title = if (isDelete) "Delete Review?" else "Hide Review?",
            message = if (isDelete) "Permanently delete ${rev.customerName}'s review?" else "Hide this review from Vastraline storefront?",
            confirmLabel = if (isDelete) "Delete" else "Hide Review",
            onConfirm = {
                confirmAction = null
                if (isDelete) onDeleteReview(rev.id) else onUpdateReview(rev.id, ReviewStatus.HIDDEN, null)
            },
            onDismiss = { confirmAction = null },
        )
    }
}
