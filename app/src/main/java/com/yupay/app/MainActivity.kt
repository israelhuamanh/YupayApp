package com.yupay.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yupay.app.core.components.YupayInlineLoadingIndicator
import com.yupay.app.core.design.theme.YupayTheme
import com.yupay.app.core.navigation.YupayMainScaffold
import com.yupay.app.feature.orders.presentation.OrdersViewModel
import com.yupay.app.feature.prices.presentation.PricesViewModel
import com.yupay.app.feature.workers.presentation.WorkerSelectionScreen
import com.yupay.app.feature.workers.presentation.WorkerSwitchSheet
import com.yupay.app.feature.workers.presentation.WorkersViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as YupayApplication).container

        setContent {
            YupayTheme {
                val workersViewModel: WorkersViewModel = viewModel(
                    factory = appContainer.workersViewModelFactory(),
                )
                val pricesViewModel: PricesViewModel = viewModel(
                    factory = appContainer.pricesViewModelFactory(),
                )
                val ordersViewModel: OrdersViewModel = viewModel(
                    factory = appContainer.ordersViewModelFactory(),
                )
                val workersState by workersViewModel.uiState.collectAsStateWithLifecycle()
                val syncStatus by appContainer.syncStatus.collectAsStateWithLifecycle()

                when {
                    workersState.isLoading -> {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                YupayInlineLoadingIndicator(label = "Iniciando YupayApp…")
                            }
                        }
                    }

                    workersState.selectedWorker == null -> {
                        androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
                            when (val status = syncStatus) {
                                com.yupay.app.domain.model.SyncStatus.Idle -> Unit
                                com.yupay.app.domain.model.SyncStatus.Offline ->
                                    com.yupay.app.core.components.YupayStatusBanner(
                                        tone = com.yupay.app.core.components.StatusTone.Offline,
                                        message = "Sin conexión. Conéctate a internet para sincronizar trabajadores.",
                                        modifier = Modifier
                                            .statusBarsPadding()
                                            .padding(
                                                horizontal = com.yupay.app.core.design.spacing.AppSpacing.ScreenHorizontal,
                                                vertical = com.yupay.app.core.design.spacing.AppSpacing.Xs,
                                            ),
                                    )
                                com.yupay.app.domain.model.SyncStatus.Syncing ->
                                    com.yupay.app.core.components.YupayStatusBanner(
                                        tone = com.yupay.app.core.components.StatusTone.Syncing,
                                        message = "Sincronizando con el servidor…",
                                        modifier = Modifier
                                            .statusBarsPadding()
                                            .padding(
                                                horizontal = com.yupay.app.core.design.spacing.AppSpacing.ScreenHorizontal,
                                                vertical = com.yupay.app.core.design.spacing.AppSpacing.Xs,
                                            ),
                                    )
                                is com.yupay.app.domain.model.SyncStatus.Error ->
                                    com.yupay.app.core.components.YupayStatusBanner(
                                        tone = com.yupay.app.core.components.StatusTone.Error,
                                        message = status.message,
                                        modifier = Modifier
                                            .statusBarsPadding()
                                            .padding(
                                                horizontal = com.yupay.app.core.design.spacing.AppSpacing.ScreenHorizontal,
                                                vertical = com.yupay.app.core.design.spacing.AppSpacing.Xs,
                                            ),
                                    )
                            }
                            WorkerSelectionScreen(
                                state = workersState,
                                onWorkerClick = workersViewModel::onPendingWorkerClick,
                                onConfirmSelection = workersViewModel::onConfirmInitialSelection,
                                onNewWorkerNameChanged = workersViewModel::onNewWorkerNameChanged,
                                onCreateWorker = { workersViewModel.onCreateAndSelectWorker(closeSheetOnSuccess = false) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    else -> {
                        val activeWorker = workersState.selectedWorker!!
                        YupayMainScaffold(
                            activeWorkerId = activeWorker.id,
                            activeWorkerName = activeWorker.displayName,
                            pricesViewModel = pricesViewModel,
                            ordersViewModel = ordersViewModel,
                            onSwitchWorkerClick = workersViewModel::onOpenSwitchSheet,
                            syncStatus = syncStatus,
                        )

                        if (workersState.isSwitchSheetOpen) {
                            WorkerSwitchSheet(
                                state = workersState,
                                onSelectWorker = workersViewModel::onSwitchWorkerSelected,
                                onNewWorkerNameChanged = workersViewModel::onNewWorkerNameChanged,
                                onCreateWorker = { workersViewModel.onCreateAndSelectWorker(closeSheetOnSuccess = true) },
                                onDismiss = workersViewModel::onDismissSwitchSheet,
                            )
                        }
                    }
                }
            }
        }
    }
}
