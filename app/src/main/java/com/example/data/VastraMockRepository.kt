package com.example.data

import com.example.R
import com.example.domain.*
import com.example.lib.CsvStockImportRow
import com.example.lib.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.TimeUnit

class VastraMockRepository {
    private val now = System.currentTimeMillis()
    private fun daysAgo(days: Long): Long = now - TimeUnit.DAYS.toMillis(days)
    private fun daysFromNow(days: Long): Long = now + TimeUnit.DAYS.toMillis(days)
    private fun hoursAgo(hours: Long): Long = now - TimeUnit.HOURS.toMillis(hours)

    private val _state = MutableStateFlow(seedSnapshot())
    val state: StateFlow<VastraSnapshot> = _state.asStateFlow()

    var simulateNetworkError: Boolean = false

    suspend fun fetchSnapshot(forceError: Boolean = false): Result<VastraSnapshot> {
        delay(240)
        if (forceError || simulateNetworkError) {
            return Result.failure(IllegalStateException("Unable to sync Vastra store gateway. Check network and retry."))
        }
        return Result.success(_state.value)
    }

    fun getSalesTrend(range: DateRangeFilter): List<SalesPoint> = when (range) {
        DateRangeFilter.DAYS_7 -> listOf(
            SalesPoint("Mon", 58_400.0, 34),
            SalesPoint("Tue", 64_900.0, 39),
            SalesPoint("Wed", 61_200.0, 36),
            SalesPoint("Thu", 79_500.0, 48),
            SalesPoint("Fri", 92_300.0, 56),
            SalesPoint("Sat", 1_18_600.0, 71),
            SalesPoint("Sun", 1_04_800.0, 62),
        )
        DateRangeFilter.DAYS_30 -> listOf(
            SalesPoint("Wk 1", 4_12_000.0, 248),
            SalesPoint("Wk 2", 4_68_500.0, 281),
            SalesPoint("Wk 3", 5_19_000.0, 314),
            SalesPoint("Wk 4", 5_79_700.0, 346),
        )
        DateRangeFilter.DAYS_90 -> listOf(
            SalesPoint("Oct", 16_40_000.0, 995),
            SalesPoint("Nov", 21_85_000.0, 1340),
            SalesPoint("Dec", 19_79_200.0, 1189),
        )
        DateRangeFilter.YEAR_1 -> listOf(
            SalesPoint("Q1", 41_20_000.0, 2540),
            SalesPoint("Q2", 46_90_000.0, 2890),
            SalesPoint("Q3", 52_10_000.0, 3210),
            SalesPoint("Q4", 58_04_200.0, 3524),
        )
    }

    /**
     * Reconciles variant stock and product total stock from the warehouse inventory matrix
     * so Product page stock ALWAYS equals the sum of warehouse stock.
     */
    private fun syncProductsWithInventory(
        products: List<ApparelProduct>,
        inventory: List<InventoryCell>,
    ): List<ApparelProduct> {
        return products.map { prod ->
            val prodCells = inventory.filter { it.productId == prod.id }
            if (prodCells.isEmpty()) prod
            else {
                val updatedVariants = prod.variants.map { variant ->
                    val sumForCell = prodCells
                        .filter { it.size.equals(variant.size, ignoreCase = true) && it.color.equals(variant.color, ignoreCase = true) }
                        .sumOf { it.stock }
                    variant.copy(stock = sumForCell)
                }
                prod.copy(variants = updatedVariants)
            }
        }
    }

    suspend fun upsertProduct(product: ApparelProduct, changedBy: String): Result<ApparelProduct> {
        delay(180)
        _state.update { snap ->
            val exists = snap.products.any { it.id == product.id }
            val nextProductsRaw = if (exists) {
                snap.products.map { if (it.id == product.id) product else it }
            } else {
                listOf(product) + snap.products
            }

            // Keep Bengaluru FC inventory cells synchronized with variant matrix totals
            val existingCells = snap.inventory.filter { it.productId == product.id }
            val otherCells = snap.inventory.filterNot { it.productId == product.id }
            val nextCellsForProd = product.variants.flatMap { variant ->
                val matching = existingCells.filter {
                    it.size.equals(variant.size, ignoreCase = true) && it.color.equals(variant.color, ignoreCase = true)
                }
                if (matching.isNotEmpty()) {
                    val primary = matching.first()
                    val restSum = matching.drop(1).sumOf { it.stock }
                    val adjustedPrimary = (variant.stock - restSum).coerceAtLeast(0)
                    listOf(primary.copy(productTitle = product.title, sku = variant.sku, stock = adjustedPrimary, updatedAtMillis = System.currentTimeMillis())) +
                        matching.drop(1).map { it.copy(productTitle = product.title, sku = variant.sku) }
                } else {
                    listOf(
                        InventoryCell(
                            id = "INV-${product.id}-${variant.size}-${variant.color}".replace(" ", ""),
                            productId = product.id,
                            productTitle = product.title,
                            sku = variant.sku,
                            size = variant.size,
                            color = variant.color,
                            warehouse = "Bengaluru FC",
                            stock = variant.stock,
                            lowStockThreshold = defaultThresholdForSize(variant.size),
                            updatedAtMillis = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            val mergedInventory = nextCellsForProd + otherCells
            val syncedProducts = syncProductsWithInventory(nextProductsRaw, mergedInventory)
            snap.copy(products = syncedProducts, inventory = mergedInventory)
        }
        return Result.success(product)
    }

    suspend fun duplicateProduct(productId: String): Result<ApparelProduct> {
        delay(160)
        val snap = _state.value
        val source = snap.products.firstOrNull { it.id == productId }
            ?: return Result.failure(NoSuchElementException("Product not found"))
        val copyId = "VST-PRD-${(300..999).random()}"
        val copySku = "${source.sku}-COPY"
        val duplicated = source.copy(
            id = copyId,
            title = "${source.title} (Copy)",
            sku = copySku,
            status = ProductPublishStatus.DRAFT,
            unitsSold = 0,
            variants = source.variants.mapIndexed { idx, v ->
                v.copy(id = "VAR-$copyId-$idx", sku = "$copySku-${v.size}")
            },
        )
        return upsertProduct(duplicated, "System Duplicate")
    }

    suspend fun setProductPublishStatus(productId: String, status: ProductPublishStatus): Result<ApparelProduct> {
        delay(140)
        var updated: ApparelProduct? = null
        _state.update { snap ->
            val next = snap.products.map {
                if (it.id == productId) it.copy(status = status).also { u -> updated = u } else it
            }
            snap.copy(products = next)
        }
        return updated?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("Product not found"))
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        delay(160)
        _state.update { snap ->
            snap.copy(
                products = snap.products.filterNot { it.id == productId },
                inventory = snap.inventory.filterNot { it.productId == productId },
            )
        }
        return Result.success(Unit)
    }

    suspend fun updateInventoryCell(
        cellId: String,
        newQty: Int,
        changedBy: String,
        source: String = "Inline Edit",
    ): Result<InventoryCell> {
        delay(150)
        var updatedCell: InventoryCell? = null
        _state.update { snap ->
            val ts = System.currentTimeMillis()
            val logs = snap.inventoryAuditLog.toMutableList()
            val nextInv = snap.inventory.map { cell ->
                if (cell.id == cellId) {
                    if (cell.stock != newQty) {
                        logs.add(
                            0,
                            InventoryAuditEntry(
                                id = "AUD-$ts-${cell.id}",
                                changedBy = changedBy,
                                timestampMillis = ts,
                                sku = cell.sku,
                                size = cell.size,
                                warehouse = cell.warehouse,
                                fromStock = cell.stock,
                                toStock = newQty,
                                source = source,
                            ),
                        )
                    }
                    cell.copy(stock = newQty, updatedAtMillis = ts).also { updatedCell = it }
                } else {
                    cell
                }
            }
            snap.copy(
                inventory = nextInv,
                products = syncProductsWithInventory(snap.products, nextInv),
                inventoryAuditLog = logs.take(40),
            )
        }
        return updatedCell?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("Inventory row not found"))
    }

    suspend fun applyCsvStockImport(rows: List<CsvStockImportRow>, changedBy: String): Result<Int> {
        delay(200)
        var applied = 0
        val ts = System.currentTimeMillis()
        _state.update { snap ->
            val logs = snap.inventoryAuditLog.toMutableList()
            val nextInv = snap.inventory.map { cell ->
                val match = rows.firstOrNull { row ->
                    row.error == null &&
                        row.quantity != null &&
                        row.sku.equals(cell.sku, ignoreCase = true) &&
                        row.size.equals(cell.size, ignoreCase = true) &&
                        row.warehouse.equals(cell.warehouse, ignoreCase = true)
                }
                if (match != null && match.quantity != null && match.quantity != cell.stock) {
                    applied++
                    logs.add(
                        0,
                        InventoryAuditEntry(
                            id = "AUD-$ts-${cell.id}",
                            changedBy = changedBy,
                            timestampMillis = ts,
                            sku = cell.sku,
                            size = cell.size,
                            warehouse = cell.warehouse,
                            fromStock = cell.stock,
                            toStock = match.quantity,
                            source = "CSV Import",
                        ),
                    )
                    cell.copy(stock = match.quantity, updatedAtMillis = ts)
                } else {
                    cell
                }
            }
            snap.copy(
                inventory = nextInv,
                products = syncProductsWithInventory(snap.products, nextInv),
                inventoryAuditLog = logs.take(40),
            )
        }
        return Result.success(applied)
    }

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus, note: String): Result<Order> {
        delay(160)
        var updated: Order? = null
        _state.update { snap ->
            val nextOrders = snap.orders.map { order ->
                if (order.id == orderId) {
                    val stage = when (status) {
                        OrderStatus.PLACED -> OrderTimelineStage.PLACED
                        OrderStatus.PACKED -> OrderTimelineStage.PACKED
                        OrderStatus.SHIPPED -> OrderTimelineStage.SHIPPED
                        OrderStatus.DELIVERED -> OrderTimelineStage.DELIVERED
                        OrderStatus.CANCELLED -> OrderTimelineStage.CANCELLED
                        OrderStatus.RTO -> OrderTimelineStage.RTO
                        OrderStatus.RETURNED -> OrderTimelineStage.DELIVERED
                    }
                    val nextAwb = if (status == OrderStatus.PACKED && order.awbNumber == "Pending") {
                        "BLUEDART-${(100000..999999).random()}"
                    } else order.awbNumber
                    val event = OrderTimelineEvent(
                        stage = stage,
                        timestampMillis = System.currentTimeMillis(),
                        note = note.ifBlank { "Updated to ${status.label} by admin" },
                    )
                    order.copy(
                        status = status,
                        awbNumber = nextAwb,
                        timeline = order.timeline + event,
                    ).also { updated = it }
                } else {
                    order
                }
            }
            snap.copy(orders = nextOrders)
        }
        return updated?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("Order not found"))
    }

    suspend fun bulkOrderAction(orderIds: Set<String>, status: OrderStatus, generateAwb: Boolean): Result<Int> {
        delay(200)
        var count = 0
        _state.update { snap ->
            val next = snap.orders.map { order ->
                if (order.id in orderIds) {
                    count++
                    val awb = if (generateAwb && order.awbNumber == "Pending") {
                        "DELHIVERY-${(100000..999999).random()}"
                    } else order.awbNumber
                    val stage = when {
                        generateAwb -> OrderTimelineStage.AWB_GENERATED
                        status == OrderStatus.PACKED -> OrderTimelineStage.PACKED
                        status == OrderStatus.SHIPPED -> OrderTimelineStage.SHIPPED
                        else -> OrderTimelineStage.PACKED
                    }
                    order.copy(
                        status = status,
                        awbNumber = awb,
                        timeline = order.timeline + OrderTimelineEvent(
                            stage = stage,
                            timestampMillis = System.currentTimeMillis(),
                            note = if (generateAwb) "AWB $awb generated in bulk" else "Bulk marked ${status.label}",
                        ),
                    )
                } else order
            }
            snap.copy(orders = next)
        }
        return Result.success(count)
    }

    suspend fun resolveReturn(
        returnId: String,
        targetStatus: ReturnStatus,
        reasonNote: String?,
        exchangeSize: String? = null,
    ): Result<ReturnRequest> {
        delay(180)
        var resolved: ReturnRequest? = null
        _state.update { snap ->
            var nextInventory = snap.inventory
            val nextReturns = snap.returns.map { req ->
                if (req.id == returnId) {
                    if (targetStatus == ReturnStatus.EXCHANGED && exchangeSize != null) {
                        // Reserve 1 unit of requested exchange size from inventory
                        var decremented = false
                        nextInventory = nextInventory.map { cell ->
                            if (!decremented && cell.productId == req.productId && cell.size.equals(exchangeSize, ignoreCase = true) && cell.stock > 0) {
                                decremented = true
                                cell.copy(stock = cell.stock - 1, updatedAtMillis = System.currentTimeMillis())
                            } else cell
                        }
                    }
                    val refundStatus = when (targetStatus) {
                        ReturnStatus.APPROVED -> "Initiated to ${req.originalPaymentMode}"
                        ReturnStatus.REFUNDED -> "Credited via ${req.originalPaymentMode}"
                        ReturnStatus.EXCHANGED -> "Replacement size $exchangeSize dispatched (No refund)"
                        ReturnStatus.REJECTED -> "Closed — Rejected"
                        ReturnStatus.PENDING -> "Awaiting review"
                    }
                    req.copy(
                        status = targetStatus,
                        refundTrackingStatus = refundStatus,
                        resolutionNote = reasonNote ?: refundStatus,
                    ).also { resolved = it }
                } else req
            }
            snap.copy(
                returns = nextReturns,
                inventory = nextInventory,
                products = syncProductsWithInventory(snap.products, nextInventory),
            )
        }
        return resolved?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("Return not found"))
    }

    suspend fun releasePayout(settlementId: String): Result<SettlementCycle> {
        delay(550) // Explicit processing delay so button disabled state is observable
        var updated: SettlementCycle? = null
        _state.update { snap ->
            val next = snap.settlements.map { item ->
                if (item.id == settlementId) {
                    item.copy(
                        status = SettlementStatus.SETTLED,
                        payoutDateMillis = System.currentTimeMillis(),
                        utrNumber = "UTR${(100000000..999999999).random()}",
                    ).also { updated = it }
                } else item
            }
            snap.copy(settlements = next)
        }
        return updated?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("Settlement not found"))
    }

    suspend fun markCodReceived(batchId: String): Result<CodRemittanceBatch> {
        delay(220)
        var updated: CodRemittanceBatch? = null
        _state.update { snap ->
            val next = snap.codBatches.map { b ->
                if (b.id == batchId) {
                    b.copy(
                        receivedInr = b.receivedInr + b.pendingRemittanceInr,
                        pendingRemittanceInr = 0.0,
                        status = CodRemittanceStatus.RECEIVED,
                        utrNumber = "CODUTR${(100000..999999).random()}",
                        updatedAtMillis = System.currentTimeMillis(),
                    ).also { updated = it }
                } else b
            }
            snap.copy(codBatches = next)
        }
        return updated?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("COD batch not found"))
    }

    suspend fun updateReview(reviewId: String, status: ReviewStatus?, reply: String?): Result<ProductReview> {
        delay(150)
        var updated: ProductReview? = null
        _state.update { snap ->
            val next = snap.reviews.map { r ->
                if (r.id == reviewId) {
                    r.copy(
                        status = status ?: r.status,
                        reply = reply ?: r.reply,
                    ).also { updated = it }
                } else r
            }
            snap.copy(reviews = next)
        }
        return updated?.let { Result.success(it) } ?: Result.failure(NoSuchElementException("Review not found"))
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        delay(140)
        _state.update { snap -> snap.copy(reviews = snap.reviews.filterNot { it.id == reviewId }) }
        return Result.success(Unit)
    }

    suspend fun upsertCoupon(coupon: Coupon): Result<Coupon> {
        delay(160)
        _state.update { snap ->
            val exists = snap.coupons.any { it.id == coupon.id }
            val next = if (exists) snap.coupons.map { if (it.id == coupon.id) coupon else it } else listOf(coupon) + snap.coupons
            snap.copy(coupons = next)
        }
        return Result.success(coupon)
    }

    suspend fun toggleCoupon(couponId: String) {
        _state.update { snap ->
            snap.copy(coupons = snap.coupons.map { if (it.id == couponId) it.copy(active = !it.active) else it })
        }
    }

    suspend fun upsertBanner(banner: PromoBanner): Result<PromoBanner> {
        delay(160)
        _state.update { snap ->
            val exists = snap.banners.any { it.id == banner.id }
            val next = if (exists) snap.banners.map { if (it.id == banner.id) banner else it } else listOf(banner) + snap.banners
            snap.copy(banners = next)
        }
        return Result.success(banner)
    }

    suspend fun saveSizeChart(chart: SizeChart): Result<SizeChart> {
        delay(160)
        _state.update { snap ->
            val exists = snap.sizeCharts.any { it.category == chart.category }
            val next = if (exists) snap.sizeCharts.map { if (it.category == chart.category) chart else it } else snap.sizeCharts + chart
            snap.copy(sizeCharts = next)
        }
        return Result.success(chart)
    }

    suspend fun addPincodeRule(rule: PincodeRule): Result<PincodeRule> {
        delay(150)
        _state.update { snap -> snap.copy(pincodeRules = listOf(rule) + snap.pincodeRules) }
        return Result.success(rule)
    }

    suspend fun updateStaffRole(staffId: String, role: VastraRole, active: Boolean) {
        _state.update { snap ->
            snap.copy(staffMembers = snap.staffMembers.map { if (it.id == staffId) it.copy(role = role, active = active) else it })
        }
    }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<StoreSettings> {
        delay(160)
        _state.update { it.copy(storeSettings = settings) }
        return Result.success(settings)
    }

    fun markAlertRead(alertId: String) {
        _state.update { snap ->
            snap.copy(alerts = snap.alerts.map { if (it.id == alertId) it.copy(isRead = true) else it })
        }
    }

    fun markAllAlertsRead() {
        _state.update { snap -> snap.copy(alerts = snap.alerts.map { it.copy(isRead = true) }) }
    }

    private fun defaultThresholdForSize(size: String): Int = when (size.uppercase()) {
        "S" -> 4
        "M", "L" -> 5
        "XL" -> 4
        "XXL" -> 3
        else -> 5
    }

    private fun seedSnapshot(): VastraSnapshot {
        val categories = listOf(
            CategoryInfo("CAT-1", "Shirts", "6205", "Casual, linen, Oxford, and formal button-down shirts"),
            CategoryInfo("CAT-2", "Kurtas", "6205", "Handloom & mandarin collar short/long kurta shirts"),
            CategoryInfo("CAT-3", "Polos", "6105", "Heavyweight pique & mercerized cotton polo tees"),
            CategoryInfo("CAT-4", "Trousers", "6203", "Tailored cotton chinos and linen-blend trousers"),
        )

        val collections = listOf(
            CollectionInfo("COL-1", "Summer Linen '26", "SS26", true),
            CollectionInfo("COL-2", "Workday Essentials", "Core", true),
            CollectionInfo("COL-3", "Festive Handloom", "Festive", true),
            CollectionInfo("COL-4", "Weekend Casuals", "AW26", false),
        )

        val sizeCharts = listOf(
            SizeChart(
                category = "Shirts",
                rows = listOf(
                    SizeChartMeasurementRow("S", 98.0, 92.0, 71.0, 43.0),
                    SizeChartMeasurementRow("M", 104.0, 98.0, 73.0, 45.0),
                    SizeChartMeasurementRow("L", 110.0, 104.0, 75.0, 47.0),
                    SizeChartMeasurementRow("XL", 116.0, 110.0, 77.0, 49.0),
                    SizeChartMeasurementRow("XXL", 122.0, 116.0, 79.0, 51.0),
                ),
            ),
            SizeChart(
                category = "Kurtas",
                rows = listOf(
                    SizeChartMeasurementRow("S", 100.0, 96.0, 76.0, 44.0),
                    SizeChartMeasurementRow("M", 106.0, 102.0, 78.0, 46.0),
                    SizeChartMeasurementRow("L", 112.0, 108.0, 80.0, 48.0),
                    SizeChartMeasurementRow("XL", 118.0, 114.0, 82.0, 50.0),
                ),
            ),
            SizeChart(
                category = "Polos",
                rows = listOf(
                    SizeChartMeasurementRow("S", 96.0, 92.0, 69.0, 42.0),
                    SizeChartMeasurementRow("M", 102.0, 98.0, 71.0, 44.0),
                    SizeChartMeasurementRow("L", 108.0, 104.0, 73.0, 46.0),
                    SizeChartMeasurementRow("XL", 114.0, 110.0, 75.0, 48.0),
                ),
            ),
            // Intentionally leave "Trousers" empty initially to verify graceful missing size chart handling
        )

        val productsBase = listOf(
            ApparelProduct(
                id = "VST-PRD-101",
                title = "Vastra Pure Linen Mandarin Collar Shirt",
                sku = "VST-LIN-101",
                hsnCode = "6205",
                gstRatePercent = 12.0,
                brand = "Vastra Signature",
                fabric = "100% European Flax Linen (145 GSM)",
                fit = GarmentFit.REGULAR,
                careInstructions = "Gentle cold wash, dry in shade, warm steam iron",
                occasion = "Resort & Smart Casual",
                tags = listOf("linen", "summer", "breathable", "bestseller"),
                category = "Shirts",
                collection = "Summer Linen '26",
                basePriceInr = 1_899.0,
                status = ProductPublishStatus.PUBLISHED,
                images = listOf(
                    ProductImage("IMG-1", drawableRes = R.drawable.img_vastra_linen_shirt, isPrimary = true, caption = "Sky Stripe Fold"),
                    ProductImage("IMG-2", drawableRes = R.drawable.img_vastra_oxford_shirt, isPrimary = false, caption = "Collar Detail"),
                ),
                variants = listOf(
                    VariantMatrixCell("VAR-101-S-SKY", "S", "Sky Stripe", "VST-LIN-101-S-SKY", null, 0, true),
                    VariantMatrixCell("VAR-101-M-SKY", "M", "Sky Stripe", "VST-LIN-101-M-SKY", null, 0, true),
                    VariantMatrixCell("VAR-101-L-SKY", "L", "Sky Stripe", "VST-LIN-101-L-SKY", null, 0, true),
                    VariantMatrixCell("VAR-101-XL-SKY", "XL", "Sky Stripe", "VST-LIN-101-XL-SKY", null, 0, true),
                    VariantMatrixCell("VAR-101-XXL-SKY", "XXL", "Sky Stripe", "VST-LIN-101-XXL-SKY", 1_999.0, 0, true),
                ),
                unitsSold = 312,
            ),
            ApparelProduct(
                id = "VST-PRD-102",
                title = "Vastra Tailored Navy Oxford Button-Down Shirt",
                sku = "VST-OXF-204",
                hsnCode = "6205",
                gstRatePercent = 12.0,
                brand = "Vastra Core",
                fabric = "100% Combed Supima Cotton Oxford",
                fit = GarmentFit.SLIM,
                careInstructions = "Machine wash cold, tumble dry low",
                occasion = "Office & Formal",
                tags = listOf("oxford", "office", "cotton"),
                category = "Shirts",
                collection = "Workday Essentials",
                basePriceInr = 1_499.0,
                status = ProductPublishStatus.PUBLISHED,
                images = listOf(
                    ProductImage("IMG-3", drawableRes = R.drawable.img_vastra_oxford_shirt, isPrimary = true, caption = "Navy Front"),
                ),
                variants = listOf(
                    VariantMatrixCell("VAR-102-S-NVY", "S", "Navy", "VST-OXF-204-S-NVY", null, 0, true),
                    VariantMatrixCell("VAR-102-M-NVY", "M", "Navy", "VST-OXF-204-M-NVY", null, 0, true),
                    VariantMatrixCell("VAR-102-L-NVY", "L", "Navy", "VST-OXF-204-L-NVY", null, 0, true),
                    VariantMatrixCell("VAR-102-XL-NVY", "XL", "Navy", "VST-OXF-204-XL-NVY", null, 0, true),
                ),
                unitsSold = 486,
            ),
            ApparelProduct(
                id = "VST-PRD-103",
                title = "Vastra Olive Handloom Cotton Short Kurta Shirt",
                sku = "VST-KRT-309",
                hsnCode = "6205",
                gstRatePercent = 5.0,
                brand = "Vastra Craft",
                fabric = "Handloom Slub Cotton",
                fit = GarmentFit.REGULAR,
                careInstructions = "Hand wash separately in cold water",
                occasion = "Festive & Everyday",
                tags = listOf("handloom", "kurta", "under-999"),
                category = "Kurtas",
                collection = "Festive Handloom",
                basePriceInr = 949.0,
                status = ProductPublishStatus.PUBLISHED,
                images = listOf(
                    ProductImage("IMG-4", drawableRes = R.drawable.img_vastra_kurta_shirt, isPrimary = true, caption = "Olive Look"),
                ),
                variants = listOf(
                    VariantMatrixCell("VAR-103-M-OLV", "M", "Olive", "VST-KRT-309-M-OLV", null, 0, true),
                    VariantMatrixCell("VAR-103-L-OLV", "L", "Olive", "VST-KRT-309-L-OLV", null, 0, true),
                    VariantMatrixCell("VAR-103-XL-OLV", "XL", "Olive", "VST-KRT-309-XL-OLV", null, 0, true),
                ),
                unitsSold = 274,
            ),
            ApparelProduct(
                id = "VST-PRD-104",
                title = "Vastra Heavyweight Oversized Pique Polo",
                sku = "VST-PLO-412",
                hsnCode = "6105",
                gstRatePercent = 5.0,
                brand = "Vastra Studio",
                fabric = "240 GSM Combed Cotton Pique",
                fit = GarmentFit.OVERSIZED,
                careInstructions = "Do not iron on print, wash inside out",
                occasion = "Weekend & Streetwear",
                tags = listOf("oversized", "polo", "pique"),
                category = "Polos",
                collection = "Weekend Casuals",
                basePriceInr = 899.0,
                status = ProductPublishStatus.SCHEDULED,
                scheduledPublishMillis = daysFromNow(3),
                images = emptyList(), // Intentionally empty to show graceful missing image placeholder
                variants = listOf(
                    VariantMatrixCell("VAR-104-M-BLK", "M", "Charcoal", "VST-PLO-412-M-BLK", null, 0, true),
                    VariantMatrixCell("VAR-104-L-BLK", "L", "Charcoal", "VST-PLO-412-L-BLK", null, 0, true),
                ),
                unitsSold = 92,
            ),
        )

        val inventorySeed = listOf(
            // Product 101: Linen Shirt across Bengaluru FC & Mumbai Bhiwandi
            InventoryCell("INV-1", "VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-S-SKY", "S", "Sky Stripe", "Bengaluru FC", 12, 4, hoursAgo(2)),
            InventoryCell("INV-2", "VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-M-SKY", "M", "Sky Stripe", "Bengaluru FC", 18, 5, hoursAgo(3)),
            InventoryCell("INV-3", "VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-M-SKY", "M", "Sky Stripe", "Mumbai Bhiwandi", 9, 5, hoursAgo(5)),
            InventoryCell("INV-4", "VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-L-SKY", "L", "Sky Stripe", "Bengaluru FC", 4, 5, hoursAgo(1)), // Low!
            InventoryCell("INV-5", "VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-XL-SKY", "XL", "Sky Stripe", "Delhi NCR Hub", 7, 4, hoursAgo(8)),
            InventoryCell("INV-6", "VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-XXL-SKY", "XXL", "Sky Stripe", "Bengaluru FC", 0, 3, daysAgo(1)), // Out of stock!
            // Product 102: Navy Oxford Shirt
            InventoryCell("INV-7", "VST-PRD-102", "Vastra Tailored Navy Oxford Button-Down Shirt", "VST-OXF-204-S-NVY", "S", "Navy", "Mumbai Bhiwandi", 14, 4, hoursAgo(4)),
            InventoryCell("INV-8", "VST-PRD-102", "Vastra Tailored Navy Oxford Button-Down Shirt", "VST-OXF-204-M-NVY", "M", "Navy", "Bengaluru FC", 26, 5, hoursAgo(2)),
            InventoryCell("INV-9", "VST-PRD-102", "Vastra Tailored Navy Oxford Button-Down Shirt", "VST-OXF-204-L-NVY", "L", "Navy", "Delhi NCR Hub", 3, 5, hoursAgo(6)), // Low!
            InventoryCell("INV-10", "VST-PRD-102", "Vastra Tailored Navy Oxford Button-Down Shirt", "VST-OXF-204-XL-NVY", "XL", "Navy", "Mumbai Bhiwandi", 11, 4, hoursAgo(9)),
            // Product 103: Olive Kurta Shirt
            InventoryCell("INV-11", "VST-PRD-103", "Vastra Olive Handloom Cotton Short Kurta Shirt", "VST-KRT-309-M-OLV", "M", "Olive", "Bengaluru FC", 21, 5, hoursAgo(5)),
            InventoryCell("INV-12", "VST-PRD-103", "Vastra Olive Handloom Cotton Short Kurta Shirt", "VST-KRT-309-L-OLV", "L", "Olive", "Mumbai Bhiwandi", 15, 5, hoursAgo(7)),
            InventoryCell("INV-13", "VST-PRD-103", "Vastra Olive Handloom Cotton Short Kurta Shirt", "VST-KRT-309-XL-OLV", "XL", "Olive", "Delhi NCR Hub", 2, 4, hoursAgo(3)), // Low!
            // Product 104: Oversized Polo
            InventoryCell("INV-14", "VST-PRD-104", "Vastra Heavyweight Oversized Pique Polo", "VST-PLO-412-M-BLK", "M", "Charcoal", "Bengaluru FC", 0, 5, daysAgo(1)), // Out!
            InventoryCell("INV-15", "VST-PRD-104", "Vastra Heavyweight Oversized Pique Polo", "VST-PLO-412-L-BLK", "L", "Charcoal", "Bengaluru FC", 8, 5, daysAgo(1)),
        )

        val syncedProducts = syncProductsWithInventory(productsBase, inventorySeed)

        val customers = listOf(
            CustomerProfile("CUS-01", "Aarav Sharma", "aarav.sharma@gmail.com", "+91 98450 22310", "402, Palm Grove, 12th Main, Indiranagar", "Bengaluru", "Karnataka", "560038"),
            CustomerProfile("CUS-02", "Priya Deshmukh", "priya.d@outlook.com", "+91 98201 44512", "18B, Sea Breeze Apt, Bandra West", "Mumbai", "Maharashtra", "400050"),
            CustomerProfile("CUS-03", "Rohan Malhotra", "rohan.m@yahoo.in", "+91 99110 77821", "C-24, Defence Colony", "New Delhi", "Delhi", "110024"),
            CustomerProfile("CUS-04", "Karthik Iyer", "karthik.iyer@gmail.com", "+91 94440 81209", "28, Besant Avenue, Adyar", "Chennai", "Tamil Nadu", "600020"),
            CustomerProfile("CUS-05", "Sneha Kulkarni", "sneha.k@gmail.com", "+91 98220 33194", "704, Koregaon Park Annexe", "Pune", "Maharashtra", "411001"),
            CustomerProfile("CUS-06", "Vikram Singh", "vikram.s@gmail.com", "+91 98290 55411", "45, Civil Lines, Ajmer Road", "Jaipur", "Rajasthan", "302006"),
        )

        val orders = listOf(
            Order(
                id = "VST-80421",
                customerId = "CUS-01",
                customerName = "Aarav Sharma",
                customerPhone = "+91 98450 22310",
                shippingAddress = "402, Palm Grove, 12th Main, Indiranagar",
                city = "Bengaluru",
                state = "Karnataka",
                pincode = "560038",
                channel = SalesChannel.WEBSITE,
                paymentType = PaymentType.PREPAID,
                paymentDetail = "Razorpay UPI",
                status = OrderStatus.PLACED,
                items = listOf(OrderItem("VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-M-SKY", "M", "Sky Stripe", 1, 1_899.0, 12.0)),
                totalAmountInr = 1_899.0,
                createdAtMillis = hoursAgo(2),
                courierName = "BlueDart Air",
                awbNumber = "Pending",
                trackingUrl = "https://track.vastra.in/VST-80421",
                timeline = listOf(OrderTimelineEvent(OrderTimelineStage.PLACED, hoursAgo(2), "Prepaid UPI confirmed")),
            ),
            Order(
                id = "VST-80420",
                customerId = "CUS-02",
                customerName = "Priya Deshmukh",
                customerPhone = "+91 98201 44512",
                shippingAddress = "18B, Sea Breeze Apt, Bandra West",
                city = "Mumbai",
                state = "Maharashtra",
                pincode = "400050",
                channel = SalesChannel.FLIPKART,
                paymentType = PaymentType.PREPAID,
                paymentDetail = "Flipkart Prepaid",
                status = OrderStatus.PACKED,
                items = listOf(OrderItem("VST-PRD-102", "Vastra Tailored Navy Oxford Button-Down Shirt", "VST-OXF-204-M-NVY", "M", "Navy", 2, 1_499.0, 12.0)),
                totalAmountInr = 2_998.0,
                createdAtMillis = hoursAgo(5),
                courierName = "Ekart Logistics",
                awbNumber = "EKART-441209",
                trackingUrl = "https://track.vastra.in/EKART-441209",
                timeline = listOf(
                    OrderTimelineEvent(OrderTimelineStage.PLACED, hoursAgo(5), "Order synced from Flipkart"),
                    OrderTimelineEvent(OrderTimelineStage.PACKED, hoursAgo(3), "Packed at Mumbai Bhiwandi"),
                    OrderTimelineEvent(OrderTimelineStage.AWB_GENERATED, hoursAgo(2), "AWB EKART-441209 generated"),
                ),
            ),
            Order(
                id = "VST-80419",
                customerId = "CUS-03",
                customerName = "Rohan Malhotra",
                customerPhone = "+91 99110 77821",
                shippingAddress = "C-24, Defence Colony",
                city = "New Delhi",
                state = "Delhi",
                pincode = "110024",
                channel = SalesChannel.MEESHO,
                paymentType = PaymentType.COD,
                paymentDetail = "Cash on Delivery",
                status = OrderStatus.SHIPPED,
                items = listOf(OrderItem("VST-PRD-103", "Vastra Olive Handloom Cotton Short Kurta Shirt", "VST-KRT-309-L-OLV", "L", "Olive", 1, 949.0, 5.0)),
                totalAmountInr = 949.0,
                createdAtMillis = hoursAgo(14),
                courierName = "Delhivery Surface",
                awbNumber = "DLV-991042",
                trackingUrl = "https://track.vastra.in/DLV-991042",
                timeline = listOf(
                    OrderTimelineEvent(OrderTimelineStage.PLACED, hoursAgo(14), "Meesho COD verified"),
                    OrderTimelineEvent(OrderTimelineStage.PACKED, hoursAgo(10), "Packed at Bengaluru FC"),
                    OrderTimelineEvent(OrderTimelineStage.AWB_GENERATED, hoursAgo(9), "AWB DLV-991042 generated"),
                    OrderTimelineEvent(OrderTimelineStage.SHIPPED, hoursAgo(6), "Dispatched to Delhi NCR Hub"),
                ),
            ),
            Order(
                id = "VST-80418",
                customerId = "CUS-04",
                customerName = "Karthik Iyer",
                customerPhone = "+91 94440 81209",
                shippingAddress = "28, Besant Avenue, Adyar",
                city = "Chennai",
                state = "Tamil Nadu",
                pincode = "600020",
                channel = SalesChannel.AMAZON,
                paymentType = PaymentType.PREPAID,
                paymentDetail = "Amazon Pay",
                status = OrderStatus.DELIVERED,
                items = listOf(OrderItem("VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-L-SKY", "L", "Sky Stripe", 1, 1_899.0, 12.0)),
                totalAmountInr = 1_899.0,
                createdAtMillis = daysAgo(3),
                courierName = "ATS Amazon",
                awbNumber = "ATS-772189",
                trackingUrl = "https://track.vastra.in/ATS-772189",
                timeline = listOf(
                    OrderTimelineEvent(OrderTimelineStage.PLACED, daysAgo(3), "Amazon Prepaid"),
                    OrderTimelineEvent(OrderTimelineStage.PACKED, daysAgo(3) + 3_600_000L, "Packed"),
                    OrderTimelineEvent(OrderTimelineStage.AWB_GENERATED, daysAgo(3) + 4_200_000L, "AWB ATS-772189"),
                    OrderTimelineEvent(OrderTimelineStage.SHIPPED, daysAgo(2), "In transit"),
                    OrderTimelineEvent(OrderTimelineStage.OUT_FOR_DELIVERY, daysAgo(1), "Out for delivery in Chennai"),
                    OrderTimelineEvent(OrderTimelineStage.DELIVERED, hoursAgo(18), "Delivered to customer"),
                ),
            ),
            Order(
                id = "VST-80417",
                customerId = "CUS-06",
                customerName = "Vikram Singh",
                customerPhone = "+91 98290 55411",
                shippingAddress = "45, Civil Lines, Ajmer Road",
                city = "Jaipur",
                state = "Rajasthan",
                pincode = "302006",
                channel = SalesChannel.MEESHO,
                paymentType = PaymentType.COD,
                paymentDetail = "Cash on Delivery",
                status = OrderStatus.RTO,
                items = listOf(OrderItem("VST-PRD-102", "Vastra Tailored Navy Oxford Button-Down Shirt", "VST-OXF-204-L-NVY", "L", "Navy", 1, 1_499.0, 12.0)),
                totalAmountInr = 1_499.0,
                createdAtMillis = daysAgo(4),
                courierName = "Delhivery Surface",
                awbNumber = "DLV-558120",
                trackingUrl = "https://track.vastra.in/DLV-558120",
                timeline = listOf(
                    OrderTimelineEvent(OrderTimelineStage.PLACED, daysAgo(4), "COD Order placed"),
                    OrderTimelineEvent(OrderTimelineStage.PACKED, daysAgo(4) + 7_200_000L, "Packed"),
                    OrderTimelineEvent(OrderTimelineStage.SHIPPED, daysAgo(3), "Shipped to Jaipur"),
                    OrderTimelineEvent(OrderTimelineStage.RTO, daysAgo(1), "Customer unreachable after 3 attempts — RTO initiated"),
                ),
            ),
            Order(
                id = "VST-80416",
                customerId = "CUS-05",
                customerName = "Sneha Kulkarni",
                customerPhone = "+91 98220 33194",
                shippingAddress = "704, Koregaon Park Annexe",
                city = "Pune",
                state = "Maharashtra",
                pincode = "411001",
                channel = SalesChannel.WEBSITE,
                paymentType = PaymentType.PREPAID,
                paymentDetail = "HDFC Card",
                status = OrderStatus.CANCELLED,
                items = listOf(OrderItem("VST-PRD-103", "Vastra Olive Handloom Cotton Short Kurta Shirt", "VST-KRT-309-M-OLV", "M", "Olive", 1, 949.0, 5.0)),
                totalAmountInr = 949.0,
                createdAtMillis = daysAgo(5),
                courierName = "BlueDart Air",
                awbNumber = "Cancelled",
                trackingUrl = "https://track.vastra.in/VST-80416",
                timeline = listOf(
                    OrderTimelineEvent(OrderTimelineStage.PLACED, daysAgo(5), "Paid via HDFC Card"),
                    OrderTimelineEvent(OrderTimelineStage.CANCELLED, daysAgo(5) + 1_800_000L, "Cancelled before dispatch"),
                ),
            ),
            Order(
                id = "VST-80415",
                customerId = "CUS-02",
                customerName = "Priya Deshmukh",
                customerPhone = "+91 98201 44512",
                shippingAddress = "18B, Sea Breeze Apt, Bandra West",
                city = "Mumbai",
                state = "Maharashtra",
                pincode = "400050",
                channel = SalesChannel.WEBSITE,
                paymentType = PaymentType.COD,
                paymentDetail = "Cash on Delivery",
                status = OrderStatus.RETURNED,
                items = listOf(OrderItem("VST-PRD-101", "Vastra Pure Linen Mandarin Collar Shirt", "VST-LIN-101-M-SKY", "M", "Sky Stripe", 1, 1_899.0, 12.0)),
                totalAmountInr = 1_899.0,
                createdAtMillis = daysAgo(6),
                courierName = "BlueDart Surface",
                awbNumber = "BD-332019",
                trackingUrl = "https://track.vastra.in/BD-332019",
                timeline = listOf(
                    OrderTimelineEvent(OrderTimelineStage.PLACED, daysAgo(6), "COD confirmed"),
                    OrderTimelineEvent(OrderTimelineStage.DELIVERED, daysAgo(3), "Delivered in Mumbai"),
                ),
            ),
        )

        val returns = listOf(
            ReturnRequest(
                id = "RET-501",
                orderId = "VST-80418",
                productId = "VST-PRD-101",
                productTitle = "Vastra Pure Linen Mandarin Collar Shirt",
                sku = "VST-LIN-101-L-SKY",
                currentSize = "L",
                color = "Sky Stripe",
                requestedExchangeSize = "XL",
                customerName = "Karthik Iyer",
                channel = SalesChannel.AMAZON,
                reason = ReturnReason.SIZE_ISSUE,
                customerNote = "Chest feels slightly snug in L; need XL exchange if available.",
                refundAmountInr = 1_899.0,
                originalPaymentMode = "Amazon Pay Prepaid",
                refundTrackingStatus = "Awaiting admin decision",
                status = ReturnStatus.PENDING,
                requestedAtMillis = hoursAgo(4),
            ),
            ReturnRequest(
                id = "RET-502",
                orderId = "VST-80415",
                productId = "VST-PRD-101",
                productTitle = "Vastra Pure Linen Mandarin Collar Shirt",
                sku = "VST-LIN-101-M-SKY",
                currentSize = "M",
                color = "Sky Stripe",
                requestedExchangeSize = "XXL",
                customerName = "Priya Deshmukh",
                channel = SalesChannel.WEBSITE,
                reason = ReturnReason.SIZE_ISSUE,
                customerNote = "Gifted to brother; XXL needed instead of M.",
                refundAmountInr = 1_899.0,
                originalPaymentMode = "Bank Transfer (COD Refund)",
                refundTrackingStatus = "Awaiting admin decision",
                status = ReturnStatus.PENDING,
                requestedAtMillis = hoursAgo(11),
            ),
            ReturnRequest(
                id = "RET-503",
                orderId = "VST-80412",
                productId = "VST-PRD-102",
                productTitle = "Vastra Tailored Navy Oxford Button-Down Shirt",
                sku = "VST-OXF-204-M-NVY",
                currentSize = "M",
                color = "Navy",
                requestedExchangeSize = null,
                customerName = "Rohan Malhotra",
                channel = SalesChannel.FLIPKART,
                reason = ReturnReason.DEFECTIVE,
                customerNote = "Top collar button loose on arrival.",
                refundAmountInr = 1_499.0,
                originalPaymentMode = "UPI Prepaid",
                refundTrackingStatus = "Credited via UPI Prepaid",
                status = ReturnStatus.REFUNDED,
                requestedAtMillis = daysAgo(4),
                resolutionNote = "Quality issue verified — refunded",
            ),
            ReturnRequest(
                id = "RET-504",
                orderId = "VST-80409",
                productId = "VST-PRD-103",
                productTitle = "Vastra Olive Handloom Cotton Short Kurta Shirt",
                sku = "VST-KRT-309-M-OLV",
                currentSize = "M",
                color = "Olive",
                requestedExchangeSize = null,
                customerName = "Sneha Kulkarni",
                channel = SalesChannel.MEESHO,
                reason = ReturnReason.CHANGED_MIND,
                customerNote = "Tags removed and worn once.",
                refundAmountInr = 949.0,
                originalPaymentMode = "COD",
                refundTrackingStatus = "Closed — Rejected",
                status = ReturnStatus.REJECTED,
                requestedAtMillis = daysAgo(5),
                resolutionNote = "Rejected: Hang tags removed and garment washed.",
            ),
        )

        val reviews = listOf(
            ProductReview(
                id = "REV-1",
                productId = "VST-PRD-101",
                productTitle = "Vastra Pure Linen Mandarin Collar Shirt",
                customerName = "Aarav Sharma",
                rating = 5,
                comment = "Crisp flax linen weave, breathes really well in Bengaluru heat. True to M size.",
                verifiedBuyer = true,
                photoRes = R.drawable.img_vastra_linen_shirt,
                status = ReviewStatus.APPROVED,
                reply = "Thank you Aarav! Glad the linen mandarin shirt keeps you cool.",
                createdAtMillis = daysAgo(2),
            ),
            ProductReview(
                id = "REV-2",
                productId = "VST-PRD-102",
                productTitle = "Vastra Tailored Navy Oxford Button-Down Shirt",
                customerName = "Rohan Malhotra",
                rating = 2,
                comment = "Slim fit is tighter at the shoulders than expected. Waiting on size guide clarity.",
                verifiedBuyer = true,
                photoRes = null,
                status = ReviewStatus.PENDING,
                reply = null,
                createdAtMillis = hoursAgo(6),
            ),
            ProductReview(
                id = "REV-3",
                productId = "VST-PRD-103",
                productTitle = "Vastra Olive Handloom Cotton Short Kurta Shirt",
                customerName = "Priya Deshmukh",
                rating = 4,
                comment = "Lovely earthy olive tone and handloom texture. Great for Friday office wear.",
                verifiedBuyer = true,
                photoRes = R.drawable.img_vastra_kurta_shirt,
                status = ReviewStatus.PENDING,
                reply = null,
                createdAtMillis = hoursAgo(14),
            ),
        )

        val pincodeRules = listOf(
            PincodeRule("PIN-1", "560038", "Bengaluru, Karnataka", codAllowed = true, prepaidOnly = false, estimatedDays = 1, courierPartner = "BlueDart Air"),
            PincodeRule("PIN-2", "400050", "Mumbai, Maharashtra", codAllowed = true, prepaidOnly = false, estimatedDays = 2, courierPartner = "Ekart Logistics"),
            PincodeRule("PIN-3", "110024", "New Delhi, Delhi", codAllowed = true, prepaidOnly = false, estimatedDays = 2, courierPartner = "Delhivery Surface"),
            PincodeRule("PIN-4", "302006", "Jaipur, Rajasthan", codAllowed = false, prepaidOnly = true, estimatedDays = 4, courierPartner = "Delhivery Air (High RTO Zone)"),
        )

        val settlements = listOf(
            SettlementCycle(
                id = "PAY-901",
                cycleLabel = "14 Dec – 20 Dec 2026",
                channel = SalesChannel.WEBSITE,
                payeeName = "Vastra Apparel Pvt Ltd (HDFC •• 4821)",
                grossSalesInr = 2_45_000.0,
                commissionFeeInr = 0.0,
                gatewayFeeInr = 4_900.0,
                gstOnFeesInr = 882.0,
                netPayoutInr = Formatters.calculateNetPayout(2_45_000.0, 0.0, 4_900.0, 882.0),
                status = SettlementStatus.PROCESSING,
                payoutDateMillis = now,
                utrNumber = null,
            ),
            SettlementCycle(
                id = "PAY-902",
                cycleLabel = "14 Dec – 20 Dec 2026",
                channel = SalesChannel.FLIPKART,
                payeeName = "Vastra Apparel Pvt Ltd (HDFC •• 4821)",
                grossSalesInr = 1_62_500.0,
                commissionFeeInr = 22_750.0,
                gatewayFeeInr = 3_250.0,
                gstOnFeesInr = 4_680.0,
                netPayoutInr = Formatters.calculateNetPayout(1_62_500.0, 22_750.0, 3_250.0, 4_680.0),
                status = SettlementStatus.PROCESSING,
                payoutDateMillis = now,
                utrNumber = null,
            ),
            SettlementCycle(
                id = "PAY-900",
                cycleLabel = "07 Dec – 13 Dec 2026",
                channel = SalesChannel.AMAZON,
                payeeName = "Vastra Apparel Pvt Ltd (HDFC •• 4821)",
                grossSalesInr = 1_84_000.0,
                commissionFeeInr = 27_600.0,
                gatewayFeeInr = 3_680.0,
                gstOnFeesInr = 5_630.40,
                netPayoutInr = Formatters.calculateNetPayout(1_84_000.0, 27_600.0, 3_680.0, 5_630.40),
                status = SettlementStatus.SETTLED,
                payoutDateMillis = daysAgo(4),
                utrNumber = "UTR884920112",
            ),
        )

        val codBatches = listOf(
            CodRemittanceBatch(
                id = "COD-401",
                courierName = "Delhivery Surface",
                batchCycle = "12 Dec – 18 Dec 2026",
                orderCount = 42,
                collectedFromCustomersInr = 68_450.0,
                courierFeeInr = 2_053.50,
                pendingRemittanceInr = 66_396.50,
                receivedInr = 0.0,
                status = CodRemittanceStatus.PENDING,
                utrNumber = null,
                updatedAtMillis = hoursAgo(6),
            ),
            CodRemittanceBatch(
                id = "COD-400",
                courierName = "Ekart Logistics",
                batchCycle = "05 Dec – 11 Dec 2026",
                orderCount = 58,
                collectedFromCustomersInr = 94_200.0,
                courierFeeInr = 2_826.0,
                pendingRemittanceInr = 0.0,
                receivedInr = 91_374.0,
                status = CodRemittanceStatus.RECEIVED,
                utrNumber = "CODUTR771902",
                updatedAtMillis = daysAgo(3),
            ),
        )

        val coupons = listOf(
            Coupon("CPN-1", "LINEN20", DiscountType.PERCENT, 20.0, 1_499.0, 500, 148, daysAgo(10), daysFromNow(20), listOf("Shirts", "Kurtas"), true),
            Coupon("CPN-2", "VASTRA300", DiscountType.FLAT, 300.0, 1_999.0, 300, 84, daysAgo(5), daysFromNow(25), listOf("Shirts", "Polos", "Trousers"), true),
        )

        val banners = listOf(
            PromoBanner("BNR-1", "Summer Linen '26 Edit", "Pure European Flax Shirts starting ₹1,499", "Summer Linen '26", R.drawable.img_vastra_linen_shirt, null, daysAgo(7), daysFromNow(21), true),
            PromoBanner("BNR-2", "Workday Oxford Classics", "Flat ₹300 off on 2+ Office Shirts", "Workday Essentials", R.drawable.img_vastra_oxford_shirt, null, daysAgo(2), daysFromNow(14), true),
        )

        val lookbookPosts = listOf(
            LookbookPost("LB-1", "Breezy Linen Mandarins for Coastal Weekends", "Pair sky-blue striped linen with natural beige chinos and loafers.", listOf("Vastra Pure Linen Mandarin Collar Shirt"), R.drawable.img_vastra_linen_shirt, daysAgo(3), true),
            LookbookPost("LB-2", "Smart Casual Handloom Kurtas at Work", "Olive slub cotton short kurtas styled for modern Indian workspaces.", listOf("Vastra Olive Handloom Cotton Short Kurta Shirt"), R.drawable.img_vastra_kurta_shirt, daysAgo(6), true),
        )

        val staff = listOf(
            StaffMember("STF-1", "Ananya Rao", "ananya@vastra.in", VastraRole.OWNER, true, hoursAgo(1)),
            StaffMember("STF-2", "Siddharth Menon", "siddharth@vastra.in", VastraRole.MANAGER, true, hoursAgo(2)),
            StaffMember("STF-3", "Rajesh Verma", "rajesh.fc@vastra.in", VastraRole.PACKER, true, hoursAgo(1)),
            StaffMember("STF-4", "Neha Kapoor", "neha.care@vastra.in", VastraRole.SUPPORT, true, hoursAgo(3)),
            StaffMember("STF-5", "Audit Partner", "audit@vastra.in", VastraRole.VIEWER, true, daysAgo(1)),
        )

        val rolePerms = mapOf(
            VastraRole.OWNER to PermissionKey.entries.toSet(),
            VastraRole.MANAGER to setOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.MANAGE_CATALOG,
                PermissionKey.PUBLISH_PRODUCTS,
                PermissionKey.MODERATE_REVIEWS,
                PermissionKey.MANAGE_ORDERS,
                PermissionKey.MANAGE_INVENTORY,
                PermissionKey.RESOLVE_RETURNS,
                PermissionKey.MANAGE_SHIPPING,
                PermissionKey.MANAGE_MARKETING,
            ),
            VastraRole.PACKER to setOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.MANAGE_ORDERS,
                PermissionKey.MANAGE_INVENTORY,
            ),
            VastraRole.SUPPORT to setOf(
                PermissionKey.VIEW_DASHBOARD,
                PermissionKey.MODERATE_REVIEWS,
                PermissionKey.MANAGE_ORDERS,
                PermissionKey.RESOLVE_RETURNS,
            ),
            VastraRole.VIEWER to setOf(
                PermissionKey.VIEW_DASHBOARD,
            ),
        )

        val storeSettings = StoreSettings(
            storeName = "Vastraline Apparel Pvt Ltd",
            supportEmail = "care@vastraline.in",
            gstin = "29AABCV8421R1Z7",
            warehouseAddress = "Plot 14, Apparel Park, Peenya Phase 2",
            warehouseCity = "Bengaluru",
            warehousePincode = "560058",
            defaultCommissionPercent = 12.0,
            settlementCycleDays = 7,
        )

        val alerts = listOf(
            StoreAlert("ALT-1", "Low / Out-of-stock SKUs (5 cells)", "Linen Mandarin L & XXL and Oxford L need restock across FCs.", AlertSeverity.LOW_STOCK, hoursAgo(1), false, AdminRoute.Inventory(lowStockOnly = true)),
            StoreAlert("ALT-2", "RTO spike detected in Jaipur (302006)", "Meesho COD RTO rate crossed 14% — review pincode COD rules.", AlertSeverity.RTO_SPIKE, hoursAgo(3), false, AdminRoute.Orders(statusFilter = OrderStatus.RTO)),
            StoreAlert("ALT-3", "2 unanswered customer reviews", "2-star fit feedback on Navy Oxford Shirt awaits support reply.", AlertSeverity.REVIEW, hoursAgo(5), false, AdminRoute.Reviews(ReviewStatus.PENDING)),
            StoreAlert("ALT-4", "1 settlement batch ready for payout", "Website Razorpay cycle ₹2,39,218.00 ready for release.", AlertSeverity.PAYMENT_FAILURE, hoursAgo(7), false, AdminRoute.Payments(SettlementStatus.PROCESSING)),
        )

        val auditSeed = listOf(
            InventoryAuditEntry("AUD-0", "Rajesh Verma (Packer)", hoursAgo(4), "VST-LIN-101-L-SKY", "L", "Bengaluru FC", 6, 4, "Inline Edit"),
            InventoryAuditEntry("AUD-1", "Siddharth Menon (Manager)", daysAgo(1), "VST-OXF-204-M-NVY", "M", "Bengaluru FC", 18, 26, "CSV Import"),
        )

        return VastraSnapshot(
            products = syncedProducts,
            categories = categories,
            collections = collections,
            sizeCharts = sizeCharts,
            reviews = reviews,
            orders = orders,
            inventory = inventorySeed,
            inventoryAuditLog = auditSeed,
            returns = returns,
            pincodeRules = pincodeRules,
            settlements = settlements,
            codBatches = codBatches,
            coupons = coupons,
            banners = banners,
            lookbookPosts = lookbookPosts,
            customers = customers,
            staffMembers = staff,
            rolePermissions = rolePerms,
            storeSettings = storeSettings,
            alerts = alerts,
        )
    }
}
