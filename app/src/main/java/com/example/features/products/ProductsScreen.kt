package com.example.features.products

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.Formatters
import com.example.lib.ProductFormErrors
import com.example.lib.Validators
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalSemanticColors
import java.util.UUID

@Composable
fun ProductsScreen(
    route: AdminRoute.Products,
    products: List<ApparelProduct>,
    categories: List<CategoryInfo>,
    collections: List<CollectionInfo>,
    canManageCatalog: Boolean,
    canPublishProducts: Boolean,
    onUpdateQueryRoute: (AdminRoute.Products) -> Unit,
    onUpsertProduct: (ApparelProduct) -> Unit,
    onDuplicateProduct: (String) -> Unit,
    onSetPublishStatus: (String, ProductPublishStatus) -> Unit,
    onDeleteProduct: (String) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var search by remember(route.search) { mutableStateOf(route.search) }
    var editingProduct by remember { mutableStateOf<ApparelProduct?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ApparelProduct?>(null) }
    var pendingPublishToggle by remember { mutableStateOf<Pair<ApparelProduct, ProductPublishStatus>?>(null) }

    val filtered = remember(products, search, route.statusFilter, route.categoryFilter) {
        val q = search.trim().lowercase()
        products.filter { p ->
            val matchQ = q.isEmpty() ||
                p.title.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) ||
                p.fabric.lowercase().contains(q) ||
                p.variants.any { it.sku.lowercase().contains(q) }
            val matchStatus = route.statusFilter == null || p.status == route.statusFilter
            val matchCat = route.categoryFilter == null || p.category == route.categoryFilter
            matchQ && matchStatus && matchCat
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("products_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Apparel Catalog", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${filtered.size} products • Stock synced with warehouse matrix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (canManageCatalog) {
                    AppButton(
                        text = "Add Shirt / Item",
                        icon = Icons.Outlined.Add,
                        onClick = {
                            editingProduct = null
                            showFormDialog = true
                        },
                        testTag = "add_product_button",
                    )
                }
            }
        }

        item {
            SectionCard {
                AppSearchField(
                    query = search,
                    onQueryChange = {
                        search = it
                        onUpdateQueryRoute(route.copy(search = it))
                    },
                    placeholder = "Search title, SKU, fabric, or variant SKU...",
                    testTag = "products_search_input",
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = route.statusFilter == null,
                        onClick = { onUpdateQueryRoute(route.copy(statusFilter = null)) },
                        label = { Text("All (${products.size})") },
                    )
                    ProductPublishStatus.entries.forEach { st ->
                        val count = products.count { it.status == st }
                        FilterChip(
                            selected = route.statusFilter == st,
                            onClick = {
                                onUpdateQueryRoute(route.copy(statusFilter = if (route.statusFilter == st) null else st))
                            },
                            label = { Text("${st.label} ($count)") },
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Checkroom,
                    title = "No apparel items found",
                    subtitle = "Add a new shirt or adjust search/status filters.",
                    actionLabel = if (canManageCatalog) "Add Product" else null,
                    onAction = if (canManageCatalog) {
                        {
                            editingProduct = null
                            showFormDialog = true
                        }
                    } else null,
                )
            }
        } else {
            items(filtered, key = { it.id }) { product ->
                // Stock on product page ALWAYS equals sum of warehouse inventory cells (reconciled into variants)
                val totalStock = product.variants.sumOf { it.stock }
                val primaryImage = product.images.firstOrNull { it.isPrimary } ?: product.images.firstOrNull()

                SectionCard(modifier = Modifier.testTag("product_card_${product.sku}")) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        ProductImageThumb(image = primaryImage, modifier = Modifier.size(68.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = product.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                StatusBadge(label = product.status.label, tone = product.status.badgeTone())
                            }
                            Text(
                                text = "${product.sku} • HSN ${product.hsnCode} • ${product.gstRatePercent.toInt()}% GST",
                                fontFamily = JetBrainsMono,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${product.fit.label} • ${product.fabric}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = Formatters.formatInr(product.basePriceInr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Warehouse Stock: $totalStock (${product.variants.size} cells)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = when {
                                        totalStock == 0 -> semantic.danger
                                        totalStock <= 10 -> semantic.warning
                                        else -> semantic.success
                                    },
                                )
                            }
                        }
                    }

                    if (canManageCatalog || canPublishProducts) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = semantic.borderSubtle)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (canPublishProducts) {
                                val nextStatus = if (product.status == ProductPublishStatus.PUBLISHED) {
                                    ProductPublishStatus.DRAFT
                                } else {
                                    ProductPublishStatus.PUBLISHED
                                }
                                AppButton(
                                    text = if (nextStatus == ProductPublishStatus.PUBLISHED) "Publish" else "Unpublish",
                                    variant = if (nextStatus == ProductPublishStatus.PUBLISHED) ButtonVariant.APPROVE else ButtonVariant.OUTLINE,
                                    onClick = { pendingPublishToggle = product to nextStatus },
                                )
                            }
                            if (canManageCatalog) {
                                AppButton(
                                    text = "Edit",
                                    icon = Icons.Outlined.Edit,
                                    variant = ButtonVariant.OUTLINE,
                                    onClick = {
                                        editingProduct = product
                                        showFormDialog = true
                                    },
                                )
                                AppButton(
                                    text = "Duplicate",
                                    icon = Icons.Outlined.ContentCopy,
                                    variant = ButtonVariant.SECONDARY,
                                    onClick = { onDuplicateProduct(product.id) },
                                )
                                Spacer(Modifier.width(4.dp))
                                AppButton(
                                    text = "Delete",
                                    variant = ButtonVariant.DESTRUCTIVE,
                                    onClick = { pendingDelete = product },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        ApparelProductFormDialog(
            initial = editingProduct,
            categories = categories,
            collections = collections,
            onDismiss = { showFormDialog = false },
            onSave = { prod ->
                showFormDialog = false
                onUpsertProduct(prod)
            },
        )
    }

    pendingPublishToggle?.let { (prod, nextStatus) ->
        ConfirmationDialog(
            title = "${if (nextStatus == ProductPublishStatus.PUBLISHED) "Publish" else "Move to Draft"} ${prod.title}?",
            message = if (nextStatus == ProductPublishStatus.PUBLISHED) {
                "This item (${prod.variants.sumOf { it.stock }} units in stock) will go live on Vastraline website and synced marketplaces."
            } else {
                "Unpublishing will hide this SKU from customer storefronts until republished."
            },
            confirmLabel = if (nextStatus == ProductPublishStatus.PUBLISHED) "Confirm Publish" else "Move to Draft",
            isDestructive = nextStatus != ProductPublishStatus.PUBLISHED,
            onConfirm = {
                pendingPublishToggle = null
                onSetPublishStatus(prod.id, nextStatus)
            },
            onDismiss = { pendingPublishToggle = null },
        )
    }

    pendingDelete?.let { prod ->
        ConfirmationDialog(
            title = "Delete ${prod.title}?",
            message = "This permanently removes SKU ${prod.sku} and its warehouse inventory cells.",
            confirmLabel = "Delete Product",
            onConfirm = {
                pendingDelete = null
                onDeleteProduct(prod.id)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
fun ProductImageThumb(image: ProductImage?, modifier: Modifier = Modifier) {
    when {
        image?.customUri != null -> AsyncImage(
            model = image.customUri,
            contentDescription = image.caption,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(MaterialTheme.shapes.small),
        )
        image?.drawableRes != null -> Image(
            painter = painterResource(id = image.drawableRes),
            contentDescription = image.caption,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(MaterialTheme.shapes.small),
        )
        else -> ImagePlaceholder(label = "No Photo", modifier = modifier)
    }
}

@Composable
private fun ApparelProductFormDialog(
    initial: ApparelProduct?,
    categories: List<CategoryInfo>,
    collections: List<CollectionInfo>,
    onDismiss: () -> Unit,
    onSave: (ApparelProduct) -> Unit,
) {
    val categoryNames = remember(categories) { categories.map { it.name }.ifEmpty { listOf("Shirts", "Kurtas", "Polos", "Trousers") } }
    val collectionNames = remember(collections) { collections.map { it.name }.ifEmpty { listOf("Summer Linen '26") } }

    var title by remember { mutableStateOf(initial?.title ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: categoryNames.first()) }
    var collection by remember { mutableStateOf(initial?.collection ?: collectionNames.first()) }
    var hsnCode by remember { mutableStateOf(initial?.hsnCode ?: "6205") }
    var basePriceText by remember { mutableStateOf(initial?.basePriceInr?.toInt()?.toString() ?: "") }
    var gstEditedManually by remember { mutableStateOf(initial != null) }
    var gstRateText by remember { mutableStateOf(initial?.gstRatePercent?.toInt()?.toString() ?: "12") }
    var brand by remember { mutableStateOf(initial?.brand ?: "Vastraline Signature") }
    var fabric by remember { mutableStateOf(initial?.fabric ?: "100% Combed Cotton") }
    var fit by remember { mutableStateOf(initial?.fit ?: GarmentFit.REGULAR) }
    var careInstructions by remember { mutableStateOf(initial?.careInstructions ?: "Gentle machine wash cold, dry in shade") }
    var occasion by remember { mutableStateOf(initial?.occasion ?: "Smart Casual") }
    var tagsText by remember { mutableStateOf(initial?.tags?.joinToString(", ") ?: "cotton, summer") }

    var images by remember { mutableStateOf(initial?.images ?: emptyList()) }
    var variants by remember {
        mutableStateOf(
            initial?.variants ?: listOf(
                VariantMatrixCell("V1", "M", "Navy", "VST-NEW-M-NVY", null, 10, true),
                VariantMatrixCell("V2", "L", "Navy", "VST-NEW-L-NVY", null, 10, true),
            ),
        )
    }

    // Matrix bulk-fill controls
    var bulkSize by remember { mutableStateOf("M") }
    var bulkColor by remember { mutableStateOf("Navy") }
    var bulkStockText by remember { mutableStateOf("15") }
    var addCellSize by remember { mutableStateOf("XL") }
    var addCellColor by remember { mutableStateOf("White") }
    var errors by remember { mutableStateOf(ProductFormErrors()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val isFirst = images.isEmpty()
            images = images + ProductImage(
                id = "IMG-${System.currentTimeMillis()}",
                customUri = uri.toString(),
                isPrimary = isFirst,
                caption = "Uploaded Image",
            )
        }
    }

    fun submit(targetStatus: ProductPublishStatus) {
        val validation = Validators.validateProductForm(
            title = title,
            sku = sku,
            hsnCode = hsnCode,
            gstRateInput = gstRateText,
            brand = brand,
            fabric = fabric,
            category = category,
            basePriceInput = basePriceText,
            variantCount = variants.size,
            isPublishing = targetStatus != ProductPublishStatus.DRAFT,
        )
        errors = validation
        if (!validation.isValid) return

        val prodId = initial?.id ?: "VST-PRD-${UUID.randomUUID().toString().take(4).uppercase()}"
        val saved = ApparelProduct(
            id = prodId,
            title = title.trim(),
            sku = sku.trim().uppercase(),
            hsnCode = hsnCode.trim(),
            gstRatePercent = gstRateText.trim().toDouble(),
            brand = brand.trim(),
            fabric = fabric.trim(),
            fit = fit,
            careInstructions = careInstructions.trim(),
            occasion = occasion.trim(),
            tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            category = category,
            collection = collection,
            basePriceInr = basePriceText.trim().toDouble(),
            status = targetStatus,
            scheduledPublishMillis = if (targetStatus == ProductPublishStatus.SCHEDULED) System.currentTimeMillis() + 86_400_000L else null,
            images = images,
            variants = variants,
            unitsSold = initial?.unitsSold ?: 0,
        )
        onSave(saved)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Apparel Listing" else "Edit ${initial.sku}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Image Gallery Reorder & Placeholder
                Text("Image Gallery (${images.size})", style = MaterialTheme.typography.titleSmall)
                if (images.isEmpty()) {
                    ImagePlaceholder(label = "Missing image placeholder", modifier = Modifier.fillMaxWidth().height(72.dp))
                } else {
                    images.forEachIndexed { idx, img ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                ProductImageThumb(image = img, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (img.isPrimary) "Primary • ${img.caption}" else img.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row {
                                IconButton(
                                    enabled = idx > 0,
                                    onClick = {
                                        val mutable = images.toMutableList()
                                        val item = mutable.removeAt(idx)
                                        mutable.add(idx - 1, item)
                                        images = mutable
                                    },
                                ) { Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp)) }
                                IconButton(
                                    onClick = {
                                        images = images.mapIndexed { i, item -> item.copy(isPrimary = i == idx) }
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (img.isPrimary) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Set primary",
                                        tint = if (img.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                AppButton(
                    text = "Add Photo",
                    icon = Icons.Outlined.AddPhotoAlternate,
                    variant = ButtonVariant.OUTLINE,
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )

                AppTextField(title, { title = it }, "Title", error = errors.title, testTag = "product_title_input")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(sku, { sku = it.uppercase() }, "Base SKU", error = errors.sku, modifier = Modifier.weight(1f), testTag = "product_sku_input")
                    AppTextField(hsnCode, { hsnCode = it }, "HSN Code", error = errors.hsnCode, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        value = basePriceText,
                        onValueChange = { next ->
                            basePriceText = next
                            if (!gstEditedManually) {
                                next.toDoubleOrNull()?.let { price ->
                                    gstRateText = Formatters.suggestApparelGstRate(price).toInt().toString()
                                }
                            }
                        },
                        label = "Price (₹)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        error = errors.basePrice,
                        modifier = Modifier.weight(1f),
                        testTag = "product_price_input",
                    )
                    AppTextField(
                        value = gstRateText,
                        onValueChange = {
                            gstEditedManually = true
                            gstRateText = it
                        },
                        label = "GST % (Auto)",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        error = errors.gstRate,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppSelectDropdown("Category", category, categoryNames, { it }, { category = it }, modifier = Modifier.weight(1f))
                    AppSelectDropdown("Fit", fit, GarmentFit.entries, { it.label }, { fit = it }, modifier = Modifier.weight(1f))
                }
                AppSelectDropdown("Collection", collection, collectionNames, { it }, { collection = it })
                AppTextField(brand, { brand = it }, "Brand", error = errors.brand)
                AppTextField(fabric, { fabric = it }, "Fabric / Material", error = errors.fabric)
                AppTextField(careInstructions, { careInstructions = it }, "Care Instructions")
                AppTextField(occasion, { occasion = it }, "Occasion")
                AppTextField(tagsText, { tagsText = it }, "Tags (comma separated)")

                // Size x Color Matrix + Bulk Fill Row/Column
                HorizontalDivider()
                Text("Size × Color Matrix (${variants.size} cells)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppTextField(bulkSize, { bulkSize = it.uppercase() }, "Size", modifier = Modifier.weight(1f))
                    AppTextField(bulkColor, { bulkColor = it }, "Color", modifier = Modifier.weight(1f))
                    AppTextField(bulkStockText, { bulkStockText = it }, "Qty", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(
                        text = "Fill Size Row",
                        variant = ButtonVariant.SECONDARY,
                        onClick = {
                            val qty = bulkStockText.toIntOrNull() ?: return@AppButton
                            variants = variants.map { if (it.size.equals(bulkSize, true)) it.copy(stock = qty) else it }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AppButton(
                        text = "Fill Color Col",
                        variant = ButtonVariant.SECONDARY,
                        onClick = {
                            val qty = bulkStockText.toIntOrNull() ?: return@AppButton
                            variants = variants.map { if (it.color.equals(bulkColor, true)) it.copy(stock = qty) else it }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                variants.forEach { cell ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${cell.size} × ${cell.color}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("${cell.sku} • Stock: ${cell.stock}", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall)
                        }
                        Switch(
                            checked = cell.active,
                            onCheckedChange = { active ->
                                variants = variants.map { if (it.id == cell.id) it.copy(active = active) else it }
                            },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppTextField(addCellSize, { addCellSize = it.uppercase() }, "Size", modifier = Modifier.weight(1f))
                    AppTextField(addCellColor, { addCellColor = it }, "Color", modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (addCellSize.isNotBlank() && addCellColor.isNotBlank()) {
                            val base = sku.ifBlank { "VST" }.uppercase()
                            val colorCode = addCellColor.trim().take(3).uppercase()
                            variants = variants + VariantMatrixCell(
                                id = "V-${System.currentTimeMillis()}",
                                size = addCellSize.trim(),
                                color = addCellColor.trim(),
                                sku = "$base-${addCellSize.trim()}-$colorCode",
                                stock = bulkStockText.toIntOrNull() ?: 5,
                            )
                        }
                    }) { Icon(Icons.Outlined.AddCircleOutline, contentDescription = "Add matrix cell") }
                }
                if (errors.variants != null) {
                    Text(errors.variants!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppButton("Draft", { submit(ProductPublishStatus.DRAFT) }, variant = ButtonVariant.OUTLINE)
                AppButton("Schedule", { submit(ProductPublishStatus.SCHEDULED) }, variant = ButtonVariant.SECONDARY)
                AppButton("Publish", { submit(ProductPublishStatus.PUBLISHED) }, variant = ButtonVariant.APPROVE, testTag = "publish_product_button")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
