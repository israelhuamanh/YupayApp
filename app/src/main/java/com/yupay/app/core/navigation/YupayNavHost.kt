package com.yupay.app.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yupay.app.core.components.StatusTone
import com.yupay.app.core.components.YupayBottomScrim
import com.yupay.app.core.components.YupayFloatingNavBar
import com.yupay.app.core.components.YupayIcons
import com.yupay.app.core.components.YupayNavItem
import com.yupay.app.core.components.YupayStatusBanner
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.domain.model.SyncStatus
import com.yupay.app.feature.orders.presentation.CreateOrderScreen
import com.yupay.app.feature.orders.presentation.OrderDetailScreen
import com.yupay.app.feature.orders.presentation.OrdersScreen
import com.yupay.app.feature.orders.presentation.OrdersViewModel
import com.yupay.app.feature.prices.presentation.PricesScreen
import com.yupay.app.feature.prices.presentation.PricesViewModel

private const val ROUTE_CREATE_ORDER = "orders/create"
private const val ROUTE_ORDER_DETAIL = "orders/{orderId}"

/**
 * Main shell hosting Navigation Compose with exclusively two top-level destinations
 * (Precios and Pedidos), secondary internal order routes, and [YupayFloatingNavBar].
 */
@Composable
fun YupayMainScaffold(
    activeWorkerId: String,
    activeWorkerName: String,
    pricesViewModel: PricesViewModel,
    ordersViewModel: OrdersViewModel,
    onSwitchWorkerClick: () -> Unit,
    modifier: Modifier = Modifier,
    syncStatus: SyncStatus = SyncStatus.Idle,
    navController: NavHostController = rememberNavController(),
) {
    val navItems = remember {
        listOf(
            YupayNavItem(
                id = YupayDestination.PRICES.route,
                label = YupayDestination.PRICES.label,
                icon = YupayIcons.Prices,
            ),
            YupayNavItem(
                id = YupayDestination.ORDERS.route,
                label = YupayDestination.ORDERS.label,
                icon = YupayIcons.Orders,
            ),
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopLevelRoute = currentRoute == YupayDestination.PRICES.route ||
        currentRoute == YupayDestination.ORDERS.route ||
        currentRoute == null
    val currentDestination = YupayDestination.fromRoute(currentRoute)
    val selectedIndex = YupayDestination.entries.indexOf(currentDestination).coerceAtLeast(0)

    val pricesState by pricesViewModel.uiState.collectAsStateWithLifecycle()
    val ordersState by ordersViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                when (syncStatus) {
                    SyncStatus.Idle -> Unit
                    SyncStatus.Offline -> YupayStatusBanner(
                        tone = StatusTone.Offline,
                        message = "Sin conexión. Los cambios requieren internet.",
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.Xs),
                    )
                    SyncStatus.Syncing -> YupayStatusBanner(
                        tone = StatusTone.Syncing,
                        message = "Sincronizando con el servidor…",
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.Xs),
                    )
                    is SyncStatus.Error -> YupayStatusBanner(
                        tone = StatusTone.Error,
                        message = syncStatus.message,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.Xs),
                    )
                }

                NavHost(
                    navController = navController,
                    startDestination = YupayDestination.PRICES.route,
                    modifier = Modifier.weight(1f),
                ) {
                composable(YupayDestination.PRICES.route) {
                    PricesScreen(
                        state = pricesState,
                        activeWorkerId = activeWorkerId,
                        activeWorkerName = activeWorkerName,
                        onSwitchWorkerClick = onSwitchWorkerClick,
                        onSearchQueryChanged = pricesViewModel::onSearchQueryChanged,
                        onClearSearch = pricesViewModel::onClearSearch,
                        onShowInactiveChanged = pricesViewModel::onShowInactiveChanged,
                        onStartInlineEdit = pricesViewModel::onStartInlineEdit,
                        onInlineDraftChanged = pricesViewModel::onInlineDraftChanged,
                        onSaveInlineEdit = pricesViewModel::onSaveInlineEdit,
                        onCancelInlineEdit = pricesViewModel::onCancelInlineEdit,
                        onOpenCreateProduct = pricesViewModel::onOpenCreateProduct,
                        onOpenEditProduct = pricesViewModel::onOpenEditProduct,
                        onDismissEditorSheet = pricesViewModel::onDismissEditorSheet,
                        onEditorNameChanged = pricesViewModel::onEditorNameChanged,
                        onEditorUnitChanged = pricesViewModel::onEditorUnitChanged,
                        onEditorPriceChanged = pricesViewModel::onEditorPriceChanged,
                        onSaveEditorSheet = pricesViewModel::onSaveEditorSheet,
                        onRequestDeactivate = pricesViewModel::onRequestDeactivate,
                        onCancelDeactivate = pricesViewModel::onCancelDeactivate,
                        onConfirmDeactivate = pricesViewModel::onConfirmDeactivate,
                        onReactivateProduct = pricesViewModel::onReactivateProduct,
                        onDiscardConflictDraft = pricesViewModel::onDiscardConflictDraft,
                        onContinueEditingAfterConflict = pricesViewModel::onContinueEditingAfterConflict,
                    )
                }

                composable(YupayDestination.ORDERS.route) {
                    OrdersScreen(
                        state = ordersState,
                        activeWorkerName = activeWorkerName,
                        onSwitchWorkerClick = onSwitchWorkerClick,
                        onNewOrderClick = {
                            ordersViewModel.onStartNewOrder()
                            navController.navigate(ROUTE_CREATE_ORDER)
                        },
                        onOrderClick = { orderId ->
                            navController.navigate("orders/$orderId")
                        },
                    )
                }

                composable(ROUTE_CREATE_ORDER) {
                    LaunchedEffect(ordersState.lastCreatedOrderId) {
                        if (ordersState.lastCreatedOrderId != null) {
                            ordersViewModel.onConsumeLastCreatedOrder()
                            navController.popBackStack()
                        }
                    }

                    CreateOrderScreen(
                        state = ordersState,
                        onBack = {
                            ordersViewModel.onCancelDraft()
                            navController.popBackStack()
                        },
                        onAcknowledgeWorkerChange = ordersViewModel::onAcknowledgeWorkerChange,
                        onSearchChanged = ordersViewModel::onDraftSearchChanged,
                        onClearSearch = ordersViewModel::onClearDraftSearch,
                        onAddProduct = ordersViewModel::onAddProductToDraft,
                        onRemoveProduct = ordersViewModel::onRemoveProductFromDraft,
                        onLineAmountChanged = ordersViewModel::onLineAmountChanged,
                        onRequestConfirm = ordersViewModel::onRequestConfirmOrder,
                        onDismissConfirm = ordersViewModel::onDismissConfirmOrder,
                        onConfirmCreate = ordersViewModel::onConfirmCreateOrder,
                    )
                }

                composable(
                    route = ROUTE_ORDER_DETAIL,
                    arguments = listOf(navArgument("orderId") { type = NavType.StringType }),
                ) { entry ->
                    val orderId = entry.arguments?.getString("orderId").orEmpty()
                    LaunchedEffect(orderId) {
                        ordersViewModel.onLoadOrderDetail(orderId)
                    }

                    OrderDetailScreen(
                        order = ordersState.selectedOrderDetail,
                        notFound = ordersState.detailNotFound,
                        onBack = {
                            ordersViewModel.onClearOrderDetail()
                            navController.popBackStack()
                        },
                    )
                }
            }
            }

            if (isTopLevelRoute) {
                YupayBottomScrim(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(1f),
                )

                YupayFloatingNavBar(
                    items = navItems,
                    selectedIndex = selectedIndex,
                    onItemSelected = { index ->
                        val target = YupayDestination.entries[index]
                        navController.navigate(target.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(2f),
                )
            }
        }
    }
}
