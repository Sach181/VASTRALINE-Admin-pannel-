package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VastraMockRepository
import com.example.domain.*
import com.example.lib.AsyncState
import com.example.lib.CsvStockImportRow
import com.example.lib.ToastMessage
import com.example.lib.ToastType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class GlobalSearchHit(
    val title: String,
    val subtitle: String,
    val category: String,
    val route: AdminRoute,
)

class AdminViewModel(
    private val repository: VastraMockRepository = VastraMockRepository(),
) : ViewModel() {

    private val _snapshotState = MutableStateFlow<AsyncState<VastraSnapshot>>(AsyncState.Loading)
    val snapshotState: StateFlow<AsyncState<VastraSnapshot>> = _snapshotState.asStateFlow()

    private val _backStack = MutableStateFlow<List<AdminRoute>>(listOf(AdminRoute.Dashboard))
    val backStack: StateFlow<List<AdminRoute>> = _backStack.asStateFlow()
    val currentRoute: StateFlow<AdminRoute> = _backStack
        .map { it.lastOrNull() ?: AdminRoute.Dashboard }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AdminRoute.Dashboard)

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _isSidebarCollapsed = MutableStateFlow(false)
    val isSidebarCollapsed: StateFlow<Boolean> = _isSidebarCollapsed.asStateFlow()

    private val _currentRole = MutableStateFlow(VastraRole.OWNER)
    val currentRole: StateFlow<VastraRole> = _currentRole.asStateFlow()

    private val _processingSettlementId = MutableStateFlow<String?>(null)
    val processingSettlementId: StateFlow<String?> = _processingSettlementId.asStateFlow()

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()

    private val _globalSearchQuery = MutableStateFlow("")
    val globalSearchQuery: StateFlow<String> = _globalSearchQuery.asStateFlow()

    private val _salesRange = MutableStateFlow(DateRangeFilter.DAYS_7)
    val salesRange: StateFlow<DateRangeFilter> = _salesRange.asStateFlow()

    val salesPoints: StateFlow<List<SalesPoint>> = _salesRange
        .map { repository.getSalesTrend(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, repository.getSalesTrend(DateRangeFilter.DAYS_7))

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val globalSearchResults: StateFlow<List<GlobalSearchHit>> = _globalSearchQuery
        .debounce(200)
        .combine(repository.state) { q, snapshot ->
            val needle = q.trim().lowercase()
            if (needle.length < 2) return@combine emptyList()
            buildList {
                snapshot.orders
                    .filter { it.id.lowercase().contains(needle) || it.customerName.lowercase().contains(needle) || it.pincode.contains(needle) }
                    .take(4)
                    .forEach { order ->
                        add(
                            GlobalSearchHit(
                                title = order.id,
                                subtitle = "${order.customerName} (${order.city} ${order.pincode}) • ${order.status.label}",
                                category = "Order",
                                route = AdminRoute.OrderDetail(order.id),
                            ),
                        )
                    }
                snapshot.products
                    .filter { it.title.lowercase().contains(needle) || it.sku.lowercase().contains(needle) || it.variants.any { v -> v.sku.lowercase().contains(needle) } }
                    .take(4)
                    .forEach { prod ->
                        val totalStock = prod.variants.sumOf { it.stock }
                        add(
                            GlobalSearchHit(
                                title = prod.title,
                                subtitle = "SKU: ${prod.sku} • Stock: $totalStock",
                                category = "SKU",
                                route = AdminRoute.Products(search = prod.sku),
                            ),
                        )
                    }
                snapshot.customers
                    .filter { it.name.lowercase().contains(needle) || it.phone.contains(needle) || it.pincode.contains(needle) }
                    .take(4)
                    .forEach { cust ->
                        add(
                            GlobalSearchHit(
                                title = cust.name,
                                subtitle = "${cust.city} (${cust.pincode}) • ${cust.phone}",
                                category = "Customer",
                                route = AdminRoute.CustomerDetail(cust.id),
                            ),
                        )
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadStore()
        viewModelScope.launch {
            repository.state.collect { snapshot ->
                if (_snapshotState.value is AsyncState.Success) {
                    _snapshotState.value = AsyncState.Success(snapshot)
                }
            }
        }
    }

    fun loadStore(forceError: Boolean = false) {
        viewModelScope.launch {
            _snapshotState.value = AsyncState.Loading
            repository.fetchSnapshot(forceError = forceError).fold(
                onSuccess = { _snapshotState.value = AsyncState.Success(it) },
                onFailure = { _snapshotState.value = AsyncState.Error(it.message ?: "Load failed") },
            )
        }
    }

    fun toggleSimulatedError() {
        repository.simulateNetworkError = !repository.simulateNetworkError
        if (repository.simulateNetworkError) {
            loadStore(forceError = true)
        } else {
            loadStore(forceError = false)
            showToast("Store gateway restored", ToastType.INFO)
        }
    }

    fun navigateTo(route: AdminRoute) {
        _backStack.update { stack ->
            if (stack.lastOrNull() == route) stack else stack + route
        }
    }

    fun navigateRoot(route: AdminRoute) {
        _backStack.value = listOf(route)
    }

    fun updateQueryRoute(route: AdminRoute) {
        _backStack.update { stack ->
            if (stack.isEmpty()) listOf(route) else stack.dropLast(1) + route
        }
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        return if (current.size > 1) {
            _backStack.value = current.dropLast(1)
            true
        } else {
            false
        }
    }

    fun toggleTheme() = _isDarkTheme.update { !it }
    fun toggleSidebar() = _isSidebarCollapsed.update { !it }
    fun setGlobalSearchQuery(query: String) { _globalSearchQuery.value = query }
    fun setSalesRange(range: DateRangeFilter) { _salesRange.value = range }

    fun setActiveRole(role: VastraRole) {
        _currentRole.value = role
        showToast("Role switched to ${role.label}", ToastType.INFO)
    }

    fun hasPermission(permission: PermissionKey): Boolean {
        val snapshot = (_snapshotState.value as? AsyncState.Success)?.data ?: return false
        val perms = snapshot.rolePermissions[_currentRole.value] ?: return false
        return permission in perms
    }

    fun showToast(text: String, type: ToastType = ToastType.SUCCESS) {
        val msg = ToastMessage(text = text, type = type)
        _toast.value = msg
        viewModelScope.launch {
            delay(3200)
            if (_toast.value?.id == msg.id) _toast.value = null
        }
    }

    fun dismissToast() { _toast.value = null }

    // --- Catalog Mutations ---

    fun upsertProduct(product: ApparelProduct) {
        if (!hasPermission(PermissionKey.MANAGE_CATALOG)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.upsertProduct(product, "${_currentRole.value.label} Admin").fold(
                onSuccess = { showToast("Saved ${it.title} (${it.status.label})") },
                onFailure = { showToast(it.message ?: "Save failed", ToastType.ERROR) },
            )
        }
    }

    fun duplicateProduct(productId: String) {
        if (!hasPermission(PermissionKey.MANAGE_CATALOG)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.duplicateProduct(productId).fold(
                onSuccess = { showToast("Duplicated as ${it.title}") },
                onFailure = { showToast(it.message ?: "Duplicate failed", ToastType.ERROR) },
            )
        }
    }

    fun setProductPublishStatus(productId: String, status: ProductPublishStatus) {
        if (!hasPermission(PermissionKey.PUBLISH_PRODUCTS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.setProductPublishStatus(productId, status).fold(
                onSuccess = { showToast("${it.title} is now ${it.status.label}") },
                onFailure = { showToast(it.message ?: "Update failed", ToastType.ERROR) },
            )
        }
    }

    fun deleteProduct(productId: String) {
        if (!hasPermission(PermissionKey.MANAGE_CATALOG)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.deleteProduct(productId).fold(
                onSuccess = { showToast("Product removed from catalog") },
                onFailure = { showToast(it.message ?: "Delete failed", ToastType.ERROR) },
            )
        }
    }

    fun saveSizeChart(chart: SizeChart) {
        if (!hasPermission(PermissionKey.MANAGE_CATALOG)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.saveSizeChart(chart).fold(
                onSuccess = { showToast("Saved ${it.category} size chart") },
                onFailure = { showToast("Save failed", ToastType.ERROR) },
            )
        }
    }

    fun updateReview(reviewId: String, status: ReviewStatus?, reply: String?) {
        if (!hasPermission(PermissionKey.MODERATE_REVIEWS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.updateReview(reviewId, status, reply).fold(
                onSuccess = { showToast("Review updated") },
                onFailure = { showToast("Review update failed", ToastType.ERROR) },
            )
        }
    }

    fun deleteReview(reviewId: String) {
        if (!hasPermission(PermissionKey.MODERATE_REVIEWS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.deleteReview(reviewId).fold(
                onSuccess = { showToast("Review deleted") },
                onFailure = { showToast("Delete failed", ToastType.ERROR) },
            )
        }
    }

    // --- Operations Mutations ---

    fun updateOrderStatus(orderId: String, status: OrderStatus, note: String) {
        if (!hasPermission(PermissionKey.MANAGE_ORDERS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.updateOrderStatus(orderId, status, note).fold(
                onSuccess = { showToast("Order $orderId updated to ${status.label}") },
                onFailure = { showToast(it.message ?: "Update failed", ToastType.ERROR) },
            )
        }
    }

    fun bulkOrderAction(orderIds: Set<String>, status: OrderStatus, generateAwb: Boolean) {
        if (!hasPermission(PermissionKey.MANAGE_ORDERS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.bulkOrderAction(orderIds, status, generateAwb).fold(
                onSuccess = { count ->
                    val action = if (generateAwb) "AWB generated for" else "Marked ${status.label}:"
                    showToast("$action $count orders")
                },
                onFailure = { showToast("Bulk action failed", ToastType.ERROR) },
            )
        }
    }

    fun updateInventoryCell(cellId: String, newQty: Int) {
        if (!hasPermission(PermissionKey.MANAGE_INVENTORY)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            val actor = "${_currentRole.value.label} (Vastraline)"
            repository.updateInventoryCell(cellId, newQty, actor).fold(
                onSuccess = { showToast("Updated ${it.sku} (${it.warehouse}) to $newQty") },
                onFailure = { showToast("Inventory update failed", ToastType.ERROR) },
            )
        }
    }

    fun applyCsvStockImport(rows: List<CsvStockImportRow>) {
        if (!hasPermission(PermissionKey.MANAGE_INVENTORY)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            val actor = "${_currentRole.value.label} (CSV Import)"
            repository.applyCsvStockImport(rows, actor).fold(
                onSuccess = { applied -> showToast("Applied stock changes to $applied warehouse cells") },
                onFailure = { showToast("CSV import failed", ToastType.ERROR) },
            )
        }
    }

    fun resolveReturn(returnId: String, targetStatus: ReturnStatus, reasonNote: String?, exchangeSize: String? = null) {
        if (!hasPermission(PermissionKey.RESOLVE_RETURNS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.resolveReturn(returnId, targetStatus, reasonNote, exchangeSize).fold(
                onSuccess = { showToast("Return ${it.id} marked ${it.status.label}") },
                onFailure = { showToast("Action failed", ToastType.ERROR) },
            )
        }
    }

    fun addPincodeRule(rule: PincodeRule) {
        if (!hasPermission(PermissionKey.MANAGE_SHIPPING)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.addPincodeRule(rule).fold(
                onSuccess = { showToast("Added pincode rule for ${it.pincode}") },
                onFailure = { showToast("Failed to add rule", ToastType.ERROR) },
            )
        }
    }

    // --- Finance & Content Mutations ---

    fun releasePayout(settlementId: String) {
        if (!hasPermission(PermissionKey.RELEASE_PAYOUTS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        if (_processingSettlementId.value != null) return
        viewModelScope.launch {
            _processingSettlementId.value = settlementId
            repository.releasePayout(settlementId).fold(
                onSuccess = { showToast("Payout ${it.id} released (${it.utrNumber})") },
                onFailure = { showToast("Payout release failed", ToastType.ERROR) },
            )
            _processingSettlementId.value = null
        }
    }

    fun markCodReceived(batchId: String) {
        if (!hasPermission(PermissionKey.RELEASE_PAYOUTS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.markCodReceived(batchId).fold(
                onSuccess = { showToast("COD batch ${it.id} marked received (${it.utrNumber})") },
                onFailure = { showToast("COD update failed", ToastType.ERROR) },
            )
        }
    }

    fun upsertCoupon(coupon: Coupon) {
        if (!hasPermission(PermissionKey.MANAGE_MARKETING)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.upsertCoupon(coupon).fold(
                onSuccess = { showToast("Saved coupon ${it.code}") },
                onFailure = { showToast("Coupon save failed", ToastType.ERROR) },
            )
        }
    }

    fun toggleCoupon(couponId: String) {
        if (!hasPermission(PermissionKey.MANAGE_MARKETING)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.toggleCoupon(couponId)
            showToast("Coupon status updated", ToastType.INFO)
        }
    }

    fun upsertBanner(banner: PromoBanner) {
        if (!hasPermission(PermissionKey.MANAGE_MARKETING)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.upsertBanner(banner).fold(
                onSuccess = { showToast("Saved banner: ${it.title}") },
                onFailure = { showToast("Banner save failed", ToastType.ERROR) },
            )
        }
    }

    fun updateStaffRole(staffId: String, role: VastraRole, active: Boolean) {
        if (!hasPermission(PermissionKey.MANAGE_STAFF_SETTINGS)) {
            showToast("Only Owner can manage staff roles", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.updateStaffRole(staffId, role, active)
            showToast("Staff role updated to ${role.label}")
        }
    }

    fun saveStoreSettings(settings: StoreSettings) {
        if (!hasPermission(PermissionKey.MANAGE_STAFF_SETTINGS)) {
            showToast("Permission denied for ${_currentRole.value.label}", ToastType.ERROR)
            return
        }
        viewModelScope.launch {
            repository.saveStoreSettings(settings).fold(
                onSuccess = { showToast("Vastraline store settings saved") },
                onFailure = { showToast("Failed to save settings", ToastType.ERROR) },
            )
        }
    }

    fun markAlertRead(id: String) = repository.markAlertRead(id)

    fun markAllAlertsRead() {
        repository.markAllAlertsRead()
        showToast("All alerts marked as read", ToastType.INFO)
    }
}
