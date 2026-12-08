package com.yupay.app.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yupay.app.core.components.YupayBottomScrim
import com.yupay.app.core.components.YupayFloatingNavBar
import com.yupay.app.core.components.YupayIcons
import com.yupay.app.core.components.YupayNavItem
import com.yupay.app.feature.orders.presentation.OrdersPlaceholderScreen
import com.yupay.app.feature.prices.presentation.PricesScreen
import com.yupay.app.feature.prices.presentation.PricesViewModel

/**
 * Main shell hosting Navigation Compose with exclusively two top-level destinations
 * (Precios and Pedidos) and [YupayFloatingNavBar].
 */
@Composable
fun YupayMainScaffold(
    activeWorkerId: String,
    activeWorkerName: String,
    pricesViewModel: PricesViewModel,
    onSwitchWorkerClick: () -> Unit,
    modifier: Modifier = Modifier,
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
    val currentDestination = YupayDestination.fromRoute(backStackEntry?.destination?.route)
    val selectedIndex = YupayDestination.entries.indexOf(currentDestination).coerceAtLeast(0)
    val pricesState by pricesViewModel.uiState.collectAsStateWithLifecycle()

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
            NavHost(
                navController = navController,
                startDestination = YupayDestination.PRICES.route,
                modifier = Modifier.fillMaxSize(),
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
                    OrdersPlaceholderScreen(
                        activeWorkerName = activeWorkerName,
                        onSwitchWorkerClick = onSwitchWorkerClick,
                    )
                }
            }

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
