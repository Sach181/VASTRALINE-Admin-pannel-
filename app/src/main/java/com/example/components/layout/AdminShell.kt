package com.example.components.layout

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.ui.*
import com.example.domain.*
import com.example.lib.ToastMessage
import com.example.ui.theme.LocalSemanticColors
import com.example.viewmodel.GlobalSearchHit
import kotlinx.coroutines.launch

@Composable
fun sectionIcon(section: AdminSection, selected: Boolean): ImageVector = when (section) {
    AdminSection.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    AdminSection.REPORTS -> if (selected) Icons.Filled.Assessment else Icons.Outlined.Assessment
    AdminSection.PRODUCTS -> if (selected) Icons.Filled.Checkroom else Icons.Outlined.Checkroom
    AdminSection.CATEGORIES -> if (selected) Icons.Filled.Category else Icons.Outlined.Category
    AdminSection.COLLECTIONS -> if (selected) Icons.Filled.Style else Icons.Outlined.Style
    AdminSection.SIZE_CHARTS -> if (selected) Icons.Filled.Straighten else Icons.Outlined.Straighten
    AdminSection.REVIEWS -> if (selected) Icons.Filled.Reviews else Icons.Outlined.Reviews
    AdminSection.ORDERS -> if (selected) Icons.Filled.ShoppingBag else Icons.Outlined.ShoppingBag
    AdminSection.INVENTORY -> if (selected) Icons.Filled.Warehouse else Icons.Outlined.Warehouse
    AdminSection.RETURNS -> if (selected) Icons.Filled.AssignmentReturn else Icons.Outlined.AssignmentReturn
    AdminSection.SHIPPING -> if (selected) Icons.Filled.LocalShipping else Icons.Outlined.LocalShipping
    AdminSection.PAYMENTS -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    AdminSection.COD_REMITTANCE -> if (selected) Icons.Filled.CurrencyRupee else Icons.Outlined.CurrencyRupee
    AdminSection.COUPONS -> if (selected) Icons.Filled.LocalOffer else Icons.Outlined.LocalOffer
    AdminSection.BANNERS -> if (selected) Icons.Filled.Campaign else Icons.Outlined.Campaign
    AdminSection.LOOKBOOK -> if (selected) Icons.Filled.AutoStories else Icons.Outlined.AutoStories
    AdminSection.STAFF -> if (selected) Icons.Filled.Badge else Icons.Outlined.Badge
    AdminSection.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    AdminSection.NOTIFICATIONS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
}

fun AdminSection.toDefaultRoute(): AdminRoute = when (this) {
    AdminSection.DASHBOARD -> AdminRoute.Dashboard
    AdminSection.REPORTS -> AdminRoute.Reports
    AdminSection.PRODUCTS -> AdminRoute.Products()
    AdminSection.CATEGORIES -> AdminRoute.Categories
    AdminSection.COLLECTIONS -> AdminRoute.Collections
    AdminSection.SIZE_CHARTS -> AdminRoute.SizeCharts()
    AdminSection.REVIEWS -> AdminRoute.Reviews()
    AdminSection.ORDERS -> AdminRoute.Orders()
    AdminSection.INVENTORY -> AdminRoute.Inventory()
    AdminSection.RETURNS -> AdminRoute.Returns()
    AdminSection.SHIPPING -> AdminRoute.Shipping
    AdminSection.PAYMENTS -> AdminRoute.Payments()
    AdminSection.COD_REMITTANCE -> AdminRoute.CodRemittance
    AdminSection.COUPONS -> AdminRoute.Coupons
    AdminSection.BANNERS -> AdminRoute.Banners
    AdminSection.LOOKBOOK -> AdminRoute.Lookbook
    AdminSection.STAFF -> AdminRoute.Staff
    AdminSection.SETTINGS -> AdminRoute.Settings
    AdminSection.NOTIFICATIONS -> AdminRoute.Notifications
}

@Composable
fun AdminShell(
    currentRoute: AdminRoute,
    unreadAlertsCount: Int,
    isDarkTheme: Boolean,
    isSidebarCollapsed: Boolean,
    activeRole: VastraRole,
    searchQuery: String,
    searchResults: List<GlobalSearchHit>,
    toast: ToastMessage?,
    onSelectSection: (AdminSection) -> Unit,
    onNavigateRoute: (AdminRoute) -> Unit,
    onSelectRole: (VastraRole) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleSidebar: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleSimulatedError: () -> Unit,
    onDismissToast: () -> Unit,
    content: @Composable () -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showGlobalSearchModal by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val isWideScreen = maxWidth >= 840.dp

        if (isWideScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                SidebarContent(
                    currentSection = currentRoute.section,
                    unreadCount = unreadAlertsCount,
                    collapsed = isSidebarCollapsed,
                    onSelectSection = onSelectSection,
                    onToggleCollapse = onToggleSidebar,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
                )
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    TopBar(
                        showMenuButton = false,
                        onOpenDrawer = {},
                        unreadCount = unreadAlertsCount,
                        isDarkTheme = isDarkTheme,
                        activeRole = activeRole,
                        onOpenSearch = { showGlobalSearchModal = true },
                        onOpenNotifications = { onSelectSection(AdminSection.NOTIFICATIONS) },
                        onOpenSettings = { onSelectSection(AdminSection.SETTINGS) },
                        onSelectRole = onSelectRole,
                        onToggleTheme = onToggleTheme,
                        onToggleSimulatedError = onToggleSimulatedError,
                    )
                    BreadcrumbsStrip(currentRoute = currentRoute, onNavigateRoute = onNavigateRoute)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        content()
                        ToastOverlay(
                            toast = toast,
                            onDismiss = onDismissToast,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(288.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        SidebarContent(
                            currentSection = currentRoute.section,
                            unreadCount = unreadAlertsCount,
                            collapsed = false,
                            onSelectSection = { section ->
                                scope.launch { drawerState.close() }
                                onSelectSection(section)
                            },
                            onToggleCollapse = { scope.launch { drawerState.close() } },
                            isMobileDrawer = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                },
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopBar(
                        showMenuButton = true,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        unreadCount = unreadAlertsCount,
                        isDarkTheme = isDarkTheme,
                        activeRole = activeRole,
                        onOpenSearch = { showGlobalSearchModal = true },
                        onOpenNotifications = { onSelectSection(AdminSection.NOTIFICATIONS) },
                        onOpenSettings = { onSelectSection(AdminSection.SETTINGS) },
                        onSelectRole = onSelectRole,
                        onToggleTheme = onToggleTheme,
                        onToggleSimulatedError = onToggleSimulatedError,
                    )
                    BreadcrumbsStrip(currentRoute = currentRoute, onNavigateRoute = onNavigateRoute)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        content()
                        ToastOverlay(
                            toast = toast,
                            onDismiss = onDismissToast,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                    MobileQuickBottomBar(
                        currentSection = currentRoute.section,
                        onSelectSection = onSelectSection,
                        onOpenMoreDrawer = { scope.launch { drawerState.open() } },
                    )
                }
            }
        }
    }

    if (showGlobalSearchModal) {
        GlobalSearchDialog(
            query = searchQuery,
            results = searchResults,
            onQueryChange = onSearchQueryChange,
            onSelectHit = { hit ->
                showGlobalSearchModal = false
                onSearchQueryChange("")
                onNavigateRoute(hit.route)
            },
            onDismiss = { showGlobalSearchModal = false },
        )
    }
}

@Composable
private fun MobileQuickBottomBar(
    currentSection: AdminSection,
    onSelectSection: (AdminSection) -> Unit,
    onOpenMoreDrawer: () -> Unit,
) {
    val quickItems = remember {
        listOf(
            AdminSection.DASHBOARD,
            AdminSection.ORDERS,
            AdminSection.PRODUCTS,
            AdminSection.INVENTORY,
        )
    }
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets.navigationBars,
    ) {
        quickItems.forEach { section ->
            val selected = currentSection == section
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectSection(section) },
                icon = { Icon(sectionIcon(section, selected), contentDescription = section.label) },
                label = {
                    Text(
                        text = section.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
        NavigationBarItem(
            selected = currentSection !in quickItems,
            onClick = onOpenMoreDrawer,
            icon = { Icon(Icons.Outlined.GridView, contentDescription = "More sections") },
            label = { Text("More", maxLines = 1) },
        )
    }
}

@Composable
private fun SidebarContent(
    currentSection: AdminSection,
    unreadCount: Int,
    collapsed: Boolean,
    onSelectSection: (AdminSection) -> Unit,
    onToggleCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    isMobileDrawer: Boolean = false,
) {
    val semantic = LocalSemanticColors.current
    val width = if (collapsed && !isMobileDrawer) 76.dp else 264.dp
    val grouped = remember { AdminSection.entries.groupBy { it.group } }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .width(width)
            .animateContentSize(),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp, horizontal = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (collapsed && !isMobileDrawer) Arrangement.Center else Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_vastraline_logo),
                            contentDescription = "Vastraline logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(MaterialTheme.shapes.small)
                                .border(1.dp, semantic.borderSubtle, MaterialTheme.shapes.small),
                        )
                        if (!collapsed || isMobileDrawer) {
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Vastraline",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Apparel Admin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (!isMobileDrawer && !collapsed) {
                        IconButton(onClick = onToggleCollapse) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Collapse sidebar")
                        }
                    }
                }

                if (!isMobileDrawer && collapsed) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        IconButton(onClick = onToggleCollapse) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Expand sidebar")
                        }
                    }
                }

                HorizontalDivider(color = semantic.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    grouped.forEach { (groupName, items) ->
                        if (!collapsed || isMobileDrawer) {
                            Text(
                                text = groupName.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 4.dp),
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                        }

                        items.forEach { section ->
                            val selected = section == currentSection
                            val badge = if (section == AdminSection.NOTIFICATIONS && unreadCount > 0) unreadCount else 0
                            NavigationDrawerItem(
                                selected = selected,
                                onClick = { onSelectSection(section) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badge > 0 && collapsed && !isMobileDrawer) {
                                                Badge { Text(badge.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = sectionIcon(section, selected),
                                            contentDescription = section.label,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                                label = {
                                    if (!collapsed || isMobileDrawer) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = section.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (badge > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                                ) {
                                                    Text(badge.toString())
                                                }
                                            }
                                        }
                                    }
                                },
                                shape = MaterialTheme.shapes.small,
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("nav_${section.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
            if (!isMobileDrawer) {
                VerticalDivider(color = semantic.borderSubtle)
            }
        }
    }
}

@Composable
private fun TopBar(
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    unreadCount: Int,
    isDarkTheme: Boolean,
    activeRole: VastraRole,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectRole: (VastraRole) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleSimulatedError: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    var showProfileMenu by remember { mutableStateOf(false) }

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showMenuButton) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("menu_drawer_button")) {
                        Icon(imageVector = Icons.Default.Menu, contentDescription = "Open navigation menu")
                    }
                    Image(
                        painter = painterResource(id = R.drawable.ic_vastraline_logo),
                        contentDescription = "Vastraline logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(MaterialTheme.shapes.small)
                            .border(1.dp, semantic.borderSubtle, MaterialTheme.shapes.small),
                    )
                    Spacer(Modifier.width(8.dp))
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .border(1.dp, semantic.borderSubtle, MaterialTheme.shapes.small)
                        .clickable(onClick = onOpenSearch)
                        .testTag("global_search_trigger"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Global search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Search orders, SKUs, customers...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                IconButton(onClick = onOpenNotifications, modifier = Modifier.testTag("notifications_bell_button")) {
                    BadgedBox(badge = { if (unreadCount > 0) Badge { Text(unreadCount.toString()) } }) {
                        Icon(imageVector = Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                }

                Box {
                    IconButton(onClick = { showProfileMenu = true }, modifier = Modifier.testTag("profile_menu_button")) {
                        Image(
                            painter = painterResource(id = R.drawable.img_admin_avatar),
                            contentDescription = "Profile menu",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .border(1.dp, semantic.borderSubtle, CircleShape),
                        )
                    }
                    DropdownMenu(expanded = showProfileMenu, onDismissRequest = { showProfileMenu = false }) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("Ananya Rao", style = MaterialTheme.typography.titleSmall)
                            Text("Role: ${activeRole.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider()
                        VastraRole.entries.forEach { role ->
                            DropdownMenuItem(
                                text = { Text("Switch Role: ${role.label}") },
                                leadingIcon = {
                                    if (role == activeRole) Icon(Icons.Default.Check, contentDescription = null)
                                    else Icon(Icons.Outlined.PersonOutline, contentDescription = null)
                                },
                                onClick = {
                                    showProfileMenu = false
                                    onSelectRole(role)
                                },
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (isDarkTheme) "Light Mode" else "Dark Mode") },
                            leadingIcon = { Icon(if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode, contentDescription = null) },
                            onClick = {
                                showProfileMenu = false
                                onToggleTheme()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Store Settings") },
                            leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                            onClick = {
                                showProfileMenu = false
                                onOpenSettings()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Simulate Network Error") },
                            leadingIcon = { Icon(Icons.Outlined.WifiOff, contentDescription = null) },
                            onClick = {
                                showProfileMenu = false
                                onToggleSimulatedError()
                            },
                        )
                    }
                }
            }
            HorizontalDivider(color = semantic.borderSubtle)
        }
    }
}

@Composable
private fun BreadcrumbsStrip(
    currentRoute: AdminRoute,
    onNavigateRoute: (AdminRoute) -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val crumbs = remember(currentRoute) {
        buildList<Pair<String, AdminRoute?>> {
            add("Home" to AdminRoute.Dashboard)
            if (currentRoute !is AdminRoute.Dashboard) {
                add(currentRoute.section.group to null)
                add(currentRoute.section.label to currentRoute.section.toDefaultRoute())
                when (currentRoute) {
                    is AdminRoute.OrderDetail -> add("#${currentRoute.orderId}" to null)
                    is AdminRoute.CustomerDetail -> add(currentRoute.customerId to null)
                    else -> Unit
                }
            }
        }
    }

    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                crumbs.forEachIndexed { idx, (label, target) ->
                    val isLast = idx == crumbs.lastIndex
                    if (idx > 0) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp).size(16.dp),
                        )
                    }
                    val clickableTarget = if (!isLast) target else null
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            isLast -> MaterialTheme.colorScheme.onSurface
                            clickableTarget != null -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = if (clickableTarget != null) {
                            Modifier.clip(MaterialTheme.shapes.extraSmall).clickable { onNavigateRoute(clickableTarget) }.padding(horizontal = 4.dp, vertical = 2.dp)
                        } else {
                            Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        },
                    )
                }
            }
            HorizontalDivider(color = semantic.borderSubtle)
        }
    }
}

@Composable
private fun GlobalSearchDialog(
    query: String,
    results: List<GlobalSearchHit>,
    onQueryChange: (String) -> Unit,
    onSelectHit: (GlobalSearchHit) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search Vastraline Store", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppSearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    placeholder = "Order ID, SKU, customer, pincode...",
                    testTag = "global_search_input",
                )
                Spacer(Modifier.height(12.dp))
                if (query.trim().length < 2) {
                    Text(
                        text = "Type at least 2 characters to search orders, apparel SKUs, or customers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (results.isEmpty()) {
                    Text(
                        text = "No matching Vastraline records for \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(results) { hit ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().clickable { onSelectHit(hit) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(hit.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(hit.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    StatusBadge(label = hit.category, tone = BadgeTone.INFO)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AppButton(text = "Close", onClick = onDismiss, variant = ButtonVariant.SECONDARY)
        },
    )
}
