package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.components.layout.AdminShell
import com.example.components.layout.toDefaultRoute
import com.example.components.ui.ErrorState
import com.example.components.ui.SkeletonLoader
import com.example.domain.AdminRoute
import com.example.domain.PermissionKey
import com.example.features.catalog.CategoriesScreen
import com.example.features.catalog.CollectionsScreen
import com.example.features.catalog.ReviewsScreen
import com.example.features.catalog.SizeChartsScreen
import com.example.features.content.BannersScreen
import com.example.features.content.LookbookScreen
import com.example.features.customers.CustomerDetailScreen
import com.example.features.dashboard.DashboardScreen
import com.example.features.finance.CodRemittanceScreen
import com.example.features.finance.CouponsScreen
import com.example.features.finance.PaymentsScreen
import com.example.features.inventory.InventoryScreen
import com.example.features.notifications.NotificationsScreen
import com.example.features.orders.OrderDetailScreen
import com.example.features.orders.OrdersScreen
import com.example.features.products.ProductsScreen
import com.example.features.reports.ReportsScreen
import com.example.features.returns.ReturnsScreen
import com.example.features.settings.SettingsScreen
import com.example.features.settings.StaffRolesScreen
import com.example.features.shipping.ShippingScreen
import com.example.lib.AsyncState
import com.example.ui.theme.VyaparAdminTheme
import com.example.viewmodel.AdminViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VastraAdminApp()
        }
    }
}

@Composable
fun VastraAdminApp(viewModel: AdminViewModel = viewModel()) {
    val snapshotState by viewModel.snapshotState.collectAsStateWithLifecycle()
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val isSidebarCollapsed by viewModel.isSidebarCollapsed.collectAsStateWithLifecycle()
    val activeRole by viewModel.currentRole.collectAsStateWithLifecycle()
    val processingSettlementId by viewModel.processingSettlementId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.globalSearchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.globalSearchResults.collectAsStateWithLifecycle()
    val salesRange by viewModel.salesRange.collectAsStateWithLifecycle()
    val salesPoints by viewModel.salesPoints.collectAsStateWithLifecycle()
    val toast by viewModel.toast.collectAsStateWithLifecycle()

    BackHandler(enabled = backStack.size > 1) {
        viewModel.navigateBack()
    }

    val unreadCount = (snapshotState as? AsyncState.Success)?.data?.alerts?.count { !it.isRead } ?: 0

    VyaparAdminTheme(darkTheme = isDarkTheme) {
        AdminShell(
            currentRoute = currentRoute,
            unreadAlertsCount = unreadCount,
            isDarkTheme = isDarkTheme,
            isSidebarCollapsed = isSidebarCollapsed,
            activeRole = activeRole,
            searchQuery = searchQuery,
            searchResults = searchResults,
            toast = toast,
            onSelectSection = { section -> viewModel.navigateRoot(section.toDefaultRoute()) },
            onNavigateRoute = { route -> viewModel.navigateTo(route) },
            onSelectRole = { role -> viewModel.setActiveRole(role) },
            onToggleTheme = { viewModel.toggleTheme() },
            onToggleSidebar = { viewModel.toggleSidebar() },
            onSearchQueryChange = { viewModel.setGlobalSearchQuery(it) },
            onToggleSimulatedError = { viewModel.toggleSimulatedError() },
            onDismissToast = { viewModel.dismissToast() },
        ) {
            when (val state = snapshotState) {
                is AsyncState.Loading -> {
                    Box(Modifier.fillMaxSize().padding(16.dp)) { SkeletonLoader() }
                }
                is AsyncState.Error -> {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        ErrorState(message = state.message, onRetry = { viewModel.loadStore(forceError = false) })
                    }
                }
                is AsyncState.Success -> {
                    val snap = state.data
                    when (val route = currentRoute) {
                        is AdminRoute.Dashboard -> DashboardScreen(
                            snapshot = snap,
                            salesRange = salesRange,
                            salesPoints = salesPoints,
                            onSelectSalesRange = { viewModel.setSalesRange(it) },
                            onNavigateRoute = { viewModel.navigateTo(it) },
                        )
                        is AdminRoute.Products -> ProductsScreen(
                            route = route,
                            products = snap.products,
                            categories = snap.categories,
                            collections = snap.collections,
                            canManageCatalog = viewModel.hasPermission(PermissionKey.MANAGE_CATALOG),
                            canPublishProducts = viewModel.hasPermission(PermissionKey.PUBLISH_PRODUCTS),
                            onUpdateQueryRoute = { viewModel.updateQueryRoute(it) },
                            onUpsertProduct = { viewModel.upsertProduct(it) },
                            onDuplicateProduct = { viewModel.duplicateProduct(it) },
                            onSetPublishStatus = { id, status -> viewModel.setProductPublishStatus(id, status) },
                            onDeleteProduct = { viewModel.deleteProduct(it) },
                        )
                        is AdminRoute.Categories -> CategoriesScreen(
                            categories = snap.categories,
                            products = snap.products,
                            onOpenCategoryProducts = { cat -> viewModel.navigateTo(AdminRoute.Products(categoryFilter = cat)) },
                        )
                        is AdminRoute.Collections -> CollectionsScreen(
                            collections = snap.collections,
                            products = snap.products,
                        )
                        is AdminRoute.SizeCharts -> SizeChartsScreen(
                            route = route,
                            categories = snap.categories,
                            sizeCharts = snap.sizeCharts,
                            canManageCatalog = viewModel.hasPermission(PermissionKey.MANAGE_CATALOG),
                            onSelectCategory = { viewModel.updateQueryRoute(it) },
                            onSaveSizeChart = { viewModel.saveSizeChart(it) },
                        )
                        is AdminRoute.Reviews -> ReviewsScreen(
                            route = route,
                            reviews = snap.reviews,
                            canModerate = viewModel.hasPermission(PermissionKey.MODERATE_REVIEWS),
                            onUpdateQueryRoute = { viewModel.updateQueryRoute(it) },
                            onUpdateReview = { id, st, reply -> viewModel.updateReview(id, st, reply) },
                            onDeleteReview = { viewModel.deleteReview(it) },
                        )
                        is AdminRoute.Orders -> OrdersScreen(
                            route = route,
                            orders = snap.orders,
                            canManageOrders = viewModel.hasPermission(PermissionKey.MANAGE_ORDERS),
                            onUpdateQueryRoute = { viewModel.updateQueryRoute(it) },
                            onOpenOrderDetail = { id -> viewModel.navigateTo(AdminRoute.OrderDetail(id)) },
                            onBulkOrderAction = { ids, status, genAwb -> viewModel.bulkOrderAction(ids, status, genAwb) },
                            onShowToast = { viewModel.showToast(it) },
                        )
                        is AdminRoute.OrderDetail -> OrderDetailScreen(
                            order = snap.orders.firstOrNull { it.id == route.orderId },
                            canManageOrders = viewModel.hasPermission(PermissionKey.MANAGE_ORDERS),
                            onBack = { viewModel.navigateBack() },
                            onUpdateStatus = { st, note -> viewModel.updateOrderStatus(route.orderId, st, note) },
                            onShowToast = { viewModel.showToast(it) },
                        )
                        is AdminRoute.Inventory -> InventoryScreen(
                            route = route,
                            inventory = snap.inventory,
                            auditLog = snap.inventoryAuditLog,
                            canManageInventory = viewModel.hasPermission(PermissionKey.MANAGE_INVENTORY),
                            onUpdateQueryRoute = { viewModel.updateQueryRoute(it) },
                            onUpdateCellStock = { id, qty -> viewModel.updateInventoryCell(id, qty) },
                            onApplyCsvImport = { rows -> viewModel.applyCsvStockImport(rows) },
                        )
                        is AdminRoute.Returns -> ReturnsScreen(
                            route = route,
                            returns = snap.returns,
                            inventory = snap.inventory,
                            canResolveReturns = viewModel.hasPermission(PermissionKey.RESOLVE_RETURNS),
                            onUpdateQueryRoute = { viewModel.updateQueryRoute(it) },
                            onResolveReturn = { id, st, note, exSize -> viewModel.resolveReturn(id, st, note, exSize) },
                        )
                        is AdminRoute.Shipping -> ShippingScreen(
                            orders = snap.orders,
                            pincodeRules = snap.pincodeRules,
                            canManageShipping = viewModel.hasPermission(PermissionKey.MANAGE_SHIPPING),
                            onAddPincodeRule = { viewModel.addPincodeRule(it) },
                            onOpenOrderDetail = { id -> viewModel.navigateTo(AdminRoute.OrderDetail(id)) },
                        )
                        is AdminRoute.Payments -> PaymentsScreen(
                            route = route,
                            settlements = snap.settlements,
                            processingSettlementId = processingSettlementId,
                            canReleasePayouts = viewModel.hasPermission(PermissionKey.RELEASE_PAYOUTS),
                            onUpdateQueryRoute = { viewModel.updateQueryRoute(it) },
                            onReleasePayout = { viewModel.releasePayout(it) },
                            onShowToast = { viewModel.showToast(it) },
                        )
                        is AdminRoute.CodRemittance -> CodRemittanceScreen(
                            batches = snap.codBatches,
                            canReleasePayouts = viewModel.hasPermission(PermissionKey.RELEASE_PAYOUTS),
                            onMarkCodReceived = { viewModel.markCodReceived(it) },
                        )
                        is AdminRoute.Coupons -> CouponsScreen(
                            coupons = snap.coupons,
                            categories = snap.categories,
                            canManageMarketing = viewModel.hasPermission(PermissionKey.MANAGE_MARKETING),
                            onUpsertCoupon = { viewModel.upsertCoupon(it) },
                            onToggleCoupon = { viewModel.toggleCoupon(it) },
                        )
                        is AdminRoute.Banners -> BannersScreen(
                            banners = snap.banners,
                            canManageMarketing = viewModel.hasPermission(PermissionKey.MANAGE_MARKETING),
                            onUpsertBanner = { viewModel.upsertBanner(it) },
                        )
                        is AdminRoute.Lookbook -> LookbookScreen(posts = snap.lookbookPosts)
                        is AdminRoute.Reports -> ReportsScreen(
                            snapshot = snap,
                            onShowToast = { viewModel.showToast(it) },
                        )
                        is AdminRoute.Staff -> StaffRolesScreen(
                            staffMembers = snap.staffMembers,
                            rolePermissions = snap.rolePermissions,
                            activeRole = activeRole,
                            canManageStaff = viewModel.hasPermission(PermissionKey.MANAGE_STAFF_SETTINGS),
                            onSelectActiveRole = { viewModel.setActiveRole(it) },
                            onUpdateStaffRole = { id, role, active -> viewModel.updateStaffRole(id, role, active) },
                        )
                        is AdminRoute.Settings -> SettingsScreen(
                            storeSettings = snap.storeSettings,
                            isDarkTheme = isDarkTheme,
                            canEditSettings = viewModel.hasPermission(PermissionKey.MANAGE_STAFF_SETTINGS),
                            onSaveStoreSettings = { viewModel.saveStoreSettings(it) },
                            onToggleTheme = { viewModel.toggleTheme() },
                        )
                        is AdminRoute.Notifications -> NotificationsScreen(
                            alerts = snap.alerts,
                            onMarkRead = { viewModel.markAlertRead(it) },
                            onMarkAllRead = { viewModel.markAllAlertsRead() },
                            onNavigateRoute = { target -> viewModel.navigateTo(target) },
                        )
                        is AdminRoute.CustomerDetail -> CustomerDetailScreen(
                            customer = snap.customers.firstOrNull { it.id == route.customerId },
                            orders = snap.orders.filter { it.customerId == route.customerId },
                            onBack = { viewModel.navigateBack() },
                            onOpenOrderDetail = { id -> viewModel.navigateTo(AdminRoute.OrderDetail(id)) },
                        )
                    }
                }
            }
        }
    }
}
