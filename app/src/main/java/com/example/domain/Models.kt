package com.example.domain

import androidx.annotation.DrawableRes

enum class AdminSection(
    val label: String,
    val group: String,
) {
    DASHBOARD("Dashboard", "Overview"),
    REPORTS("Reports", "Overview"),
    PRODUCTS("Products", "Catalog"),
    CATEGORIES("Categories", "Catalog"),
    COLLECTIONS("Collections", "Catalog"),
    SIZE_CHARTS("Size Charts", "Catalog"),
    REVIEWS("Reviews", "Catalog"),
    ORDERS("Orders", "Operations"),
    INVENTORY("Inventory", "Operations"),
    RETURNS("Returns & Exchanges", "Operations"),
    SHIPPING("Shipping", "Operations"),
    PAYMENTS("Payments", "Finance"),
    COD_REMITTANCE("COD Remittance", "Finance"),
    COUPONS("Coupons & Offers", "Finance"),
    BANNERS("Banners", "Content"),
    LOOKBOOK("Blog / Lookbook", "Content"),
    STAFF("Staff & Roles", "System"),
    SETTINGS("Settings", "System"),
    NOTIFICATIONS("Notifications", "System"),
}

sealed interface AdminRoute {
    val section: AdminSection

    data object Dashboard : AdminRoute {
        override val section = AdminSection.DASHBOARD
    }

    data class Products(
        val search: String = "",
        val statusFilter: ProductPublishStatus? = null,
        val categoryFilter: String? = null,
    ) : AdminRoute {
        override val section = AdminSection.PRODUCTS
    }

    data object Categories : AdminRoute {
        override val section = AdminSection.CATEGORIES
    }

    data object Collections : AdminRoute {
        override val section = AdminSection.COLLECTIONS
    }

    data class SizeCharts(val selectedCategory: String = "Shirts") : AdminRoute {
        override val section = AdminSection.SIZE_CHARTS
    }

    data class Reviews(val statusFilter: ReviewStatus? = null) : AdminRoute {
        override val section = AdminSection.REVIEWS
    }

    data class Orders(
        val statusFilter: OrderStatus? = null,
        val paymentFilter: PaymentType? = null,
        val channelFilter: SalesChannel? = null,
        val dateRange: DateRangeFilter? = null,
        val search: String = "",
    ) : AdminRoute {
        override val section = AdminSection.ORDERS
    }

    data class OrderDetail(val orderId: String) : AdminRoute {
        override val section = AdminSection.ORDERS
    }

    data class Inventory(
        val warehouseFilter: String? = null,
        val lowStockOnly: Boolean = false,
    ) : AdminRoute {
        override val section = AdminSection.INVENTORY
    }

    data class Returns(val statusFilter: ReturnStatus? = null) : AdminRoute {
        override val section = AdminSection.RETURNS
    }

    data object Shipping : AdminRoute {
        override val section = AdminSection.SHIPPING
    }

    data class Payments(val statusFilter: SettlementStatus? = null) : AdminRoute {
        override val section = AdminSection.PAYMENTS
    }

    data object CodRemittance : AdminRoute {
        override val section = AdminSection.COD_REMITTANCE
    }

    data object Coupons : AdminRoute {
        override val section = AdminSection.COUPONS
    }

    data object Banners : AdminRoute {
        override val section = AdminSection.BANNERS
    }

    data object Lookbook : AdminRoute {
        override val section = AdminSection.LOOKBOOK
    }

    data object Reports : AdminRoute {
        override val section = AdminSection.REPORTS
    }

    data object Staff : AdminRoute {
        override val section = AdminSection.STAFF
    }

    data object Settings : AdminRoute {
        override val section = AdminSection.SETTINGS
    }

    data object Notifications : AdminRoute {
        override val section = AdminSection.NOTIFICATIONS
    }

    data class CustomerDetail(val customerId: String) : AdminRoute {
        override val section = AdminSection.ORDERS
    }
}

enum class DateRangeFilter(val label: String, val days: Int) {
    DAYS_7("7D", 7),
    DAYS_30("30D", 30),
    DAYS_90("90D", 90),
    YEAR_1("1Y", 365),
}

data class SalesPoint(
    val label: String,
    val revenueInr: Double,
    val ordersCount: Int,
)

enum class GarmentFit(val label: String) {
    SLIM("Slim Fit"),
    REGULAR("Regular Fit"),
    OVERSIZED("Oversized"),
}

enum class ProductPublishStatus(val label: String) {
    DRAFT("Draft"),
    SCHEDULED("Scheduled"),
    PUBLISHED("Published"),
}

data class ProductImage(
    val id: String,
    @DrawableRes val drawableRes: Int? = null,
    val customUri: String? = null,
    val isPrimary: Boolean = false,
    val caption: String = "",
)

data class VariantMatrixCell(
    val id: String,
    val size: String,
    val color: String,
    val sku: String,
    val priceOverrideInr: Double? = null,
    val stock: Int,
    val active: Boolean = true,
)

data class ApparelProduct(
    val id: String,
    val title: String,
    val sku: String,
    val hsnCode: String,
    val gstRatePercent: Double,
    val brand: String,
    val fabric: String,
    val fit: GarmentFit,
    val careInstructions: String,
    val occasion: String,
    val tags: List<String>,
    val category: String,
    val collection: String,
    val basePriceInr: Double,
    val status: ProductPublishStatus,
    val scheduledPublishMillis: Long? = null,
    val images: List<ProductImage>,
    val variants: List<VariantMatrixCell>,
    val unitsSold: Int,
)

data class CategoryInfo(
    val id: String,
    val name: String,
    val hsnDefault: String,
    val description: String,
)

data class CollectionInfo(
    val id: String,
    val name: String,
    val seasonTag: String,
    val active: Boolean,
)

data class SizeChartMeasurementRow(
    val size: String,
    val chestCm: Double,
    val waistCm: Double,
    val lengthCm: Double,
    val shoulderCm: Double,
)

data class SizeChart(
    val category: String,
    val rows: List<SizeChartMeasurementRow>,
)

enum class ReviewStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    HIDDEN("Hidden"),
}

data class ProductReview(
    val id: String,
    val productId: String,
    val productTitle: String,
    val customerName: String,
    val rating: Int,
    val comment: String,
    val verifiedBuyer: Boolean,
    @DrawableRes val photoRes: Int? = null,
    val status: ReviewStatus,
    val reply: String? = null,
    val createdAtMillis: Long,
)

enum class OrderStatus(val label: String) {
    PLACED("Placed"),
    PACKED("Packed"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled"),
    RTO("RTO"),
    RETURNED("Returned"),
}

enum class PaymentType(val label: String) {
    PREPAID("Prepaid"),
    COD("COD"),
}

enum class SalesChannel(val label: String) {
    WEBSITE("Website"),
    MEESHO("Meesho"),
    FLIPKART("Flipkart"),
    AMAZON("Amazon"),
}

enum class OrderTimelineStage(val label: String) {
    PLACED("Placed"),
    PACKED("Packed"),
    AWB_GENERATED("AWB Generated"),
    SHIPPED("Shipped"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled"),
    RTO("RTO Initiated"),
}

data class OrderTimelineEvent(
    val stage: OrderTimelineStage,
    val timestampMillis: Long,
    val note: String,
)

data class OrderItem(
    val productId: String,
    val productTitle: String,
    val sku: String,
    val size: String,
    val color: String,
    val quantity: Int,
    val unitPriceInr: Double,
    val gstRatePercent: Double,
)

data class Order(
    val id: String,
    val customerId: String,
    val customerName: String,
    val customerPhone: String,
    val shippingAddress: String,
    val city: String,
    val state: String,
    val pincode: String,
    val channel: SalesChannel,
    val paymentType: PaymentType,
    val paymentDetail: String,
    val status: OrderStatus,
    val items: List<OrderItem>,
    val totalAmountInr: Double,
    val createdAtMillis: Long,
    val courierName: String,
    val awbNumber: String,
    val trackingUrl: String,
    val timeline: List<OrderTimelineEvent>,
)

data class InventoryCell(
    val id: String,
    val productId: String,
    val productTitle: String,
    val sku: String,
    val size: String,
    val color: String,
    val warehouse: String,
    val stock: Int,
    val lowStockThreshold: Int,
    val updatedAtMillis: Long,
) {
    val isOutOfStock: Boolean get() = stock <= 0
    val isLowStock: Boolean get() = stock in 1..lowStockThreshold
}

data class InventoryAuditEntry(
    val id: String,
    val changedBy: String,
    val timestampMillis: Long,
    val sku: String,
    val size: String,
    val warehouse: String,
    val fromStock: Int,
    val toStock: Int,
    val source: String,
)

enum class ReturnStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    EXCHANGED("Exchanged"),
    REFUNDED("Refunded"),
}

enum class ReturnReason(val label: String) {
    SIZE_ISSUE("Size issue"),
    WRONG_ITEM("Wrong item"),
    DEFECTIVE("Defective"),
    DAMAGED("Damaged"),
    NOT_AS_DESCRIBED("Not as described"),
    CHANGED_MIND("Changed mind"),
}

data class ReturnRequest(
    val id: String,
    val orderId: String,
    val productId: String,
    val productTitle: String,
    val sku: String,
    val currentSize: String,
    val color: String,
    val requestedExchangeSize: String?,
    val customerName: String,
    val channel: SalesChannel,
    val reason: ReturnReason,
    val customerNote: String,
    val refundAmountInr: Double,
    val originalPaymentMode: String,
    val refundTrackingStatus: String,
    val status: ReturnStatus,
    val requestedAtMillis: Long,
    val resolutionNote: String? = null,
)

data class PincodeRule(
    val id: String,
    val pincode: String,
    val cityState: String,
    val codAllowed: Boolean,
    val prepaidOnly: Boolean,
    val estimatedDays: Int,
    val courierPartner: String,
)

enum class SettlementStatus(val label: String) {
    SETTLED("Settled"),
    PROCESSING("Processing"),
    ON_HOLD("On Hold"),
}

data class SettlementCycle(
    val id: String,
    val cycleLabel: String,
    val channel: SalesChannel,
    val payeeName: String,
    val grossSalesInr: Double,
    val commissionFeeInr: Double,
    val gatewayFeeInr: Double,
    val gstOnFeesInr: Double,
    val netPayoutInr: Double,
    val status: SettlementStatus,
    val payoutDateMillis: Long,
    val utrNumber: String?,
)

enum class CodRemittanceStatus(val label: String) {
    PENDING("Pending"),
    RECEIVED("Received"),
}

data class CodRemittanceBatch(
    val id: String,
    val courierName: String,
    val batchCycle: String,
    val orderCount: Int,
    val collectedFromCustomersInr: Double,
    val courierFeeInr: Double,
    val pendingRemittanceInr: Double,
    val receivedInr: Double,
    val status: CodRemittanceStatus,
    val utrNumber: String?,
    val updatedAtMillis: Long,
)

enum class DiscountType(val label: String) {
    PERCENT("Percentage (%)"),
    FLAT("Flat (₹)"),
}

data class Coupon(
    val id: String,
    val code: String,
    val discountType: DiscountType,
    val discountValue: Double,
    val minCartInr: Double,
    val usageLimit: Int,
    val usedCount: Int,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val applicableCategories: List<String>,
    val active: Boolean,
)

data class PromoBanner(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetCollection: String,
    @DrawableRes val imageRes: Int? = null,
    val customImageUri: String? = null,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val active: Boolean,
)

data class LookbookPost(
    val id: String,
    val title: String,
    val styleNote: String,
    val featuredProducts: List<String>,
    @DrawableRes val imageRes: Int? = null,
    val publishedDateMillis: Long,
    val published: Boolean,
)

data class CustomerProfile(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val addressLine: String,
    val city: String,
    val state: String,
    val pincode: String,
)

enum class VastraRole(val label: String, val description: String) {
    OWNER("Owner", "Full store, finance, payouts, catalog, operations, and staff access"),
    MANAGER("Manager", "Catalog, orders, inventory, returns, shipping, coupons, and reports"),
    PACKER("Packer", "Orders packing/AWB and warehouse inventory counts only"),
    SUPPORT("Support", "Orders, returns & exchanges, and customer review moderation"),
    VIEWER("Viewer", "Read-only analytics, reports, and catalog monitoring"),
}

enum class PermissionKey(val label: String, val group: String) {
    VIEW_DASHBOARD("View Analytics & Reports", "Overview"),
    MANAGE_CATALOG("Edit Products, Categories & Size Charts", "Catalog"),
    PUBLISH_PRODUCTS("Publish / Schedule Products", "Catalog"),
    MODERATE_REVIEWS("Reply, Approve, Hide or Delete Reviews", "Catalog"),
    MANAGE_ORDERS("Pack, Generate AWB & Update Orders", "Operations"),
    MANAGE_INVENTORY("Edit & Import Warehouse Stock", "Operations"),
    RESOLVE_RETURNS("Approve, Exchange or Reject Returns", "Operations"),
    MANAGE_SHIPPING("Manage Pincode & Courier Rules", "Operations"),
    RELEASE_PAYOUTS("Release Payouts & Track COD Remittance", "Finance"),
    MANAGE_MARKETING("Create Coupons, Banners & Lookbooks", "Content"),
    MANAGE_STAFF_SETTINGS("Manage Staff Roles & Store Settings", "System"),
}

data class StaffMember(
    val id: String,
    val name: String,
    val email: String,
    val role: VastraRole,
    val active: Boolean,
    val lastActiveMillis: Long,
)

data class StoreSettings(
    val storeName: String,
    val supportEmail: String,
    val gstin: String,
    val warehouseAddress: String,
    val warehouseCity: String,
    val warehousePincode: String,
    val defaultCommissionPercent: Double,
    val settlementCycleDays: Int,
)

enum class AlertSeverity {
    LOW_STOCK,
    RTO_SPIKE,
    REVIEW,
    PAYMENT_FAILURE,
}

data class StoreAlert(
    val id: String,
    val title: String,
    val detail: String,
    val severity: AlertSeverity,
    val timestampMillis: Long,
    val isRead: Boolean,
    val targetRoute: AdminRoute,
)

data class VastraSnapshot(
    val products: List<ApparelProduct>,
    val categories: List<CategoryInfo>,
    val collections: List<CollectionInfo>,
    val sizeCharts: List<SizeChart>,
    val reviews: List<ProductReview>,
    val orders: List<Order>,
    val inventory: List<InventoryCell>,
    val inventoryAuditLog: List<InventoryAuditEntry>,
    val returns: List<ReturnRequest>,
    val pincodeRules: List<PincodeRule>,
    val settlements: List<SettlementCycle>,
    val codBatches: List<CodRemittanceBatch>,
    val coupons: List<Coupon>,
    val banners: List<PromoBanner>,
    val lookbookPosts: List<LookbookPost>,
    val customers: List<CustomerProfile>,
    val staffMembers: List<StaffMember>,
    val rolePermissions: Map<VastraRole, Set<PermissionKey>>,
    val storeSettings: StoreSettings,
    val alerts: List<StoreAlert>,
)
