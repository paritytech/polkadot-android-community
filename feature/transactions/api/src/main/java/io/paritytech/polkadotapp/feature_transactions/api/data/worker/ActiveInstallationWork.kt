package io.paritytech.polkadotapp.feature_transactions.api.data.worker

import androidx.work.ListenableWorker
import io.paritytech.polkadotapp.feature_transactions.api.domain.durable.ActiveInstallationState
import io.paritytech.polkadotapp.feature_transactions.api.domain.durable.ActiveInstallationStateProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.selects.select

suspend fun ActiveInstallationStateProvider.runWorkOnThisInstallation(
    work: suspend () -> ListenableWorker.Result,
): ListenableWorker.Result {
    return when (observeState().first()) {
        ActiveInstallationState.THIS_INSTALLATION -> runUntilStateChanges(work)
        ActiveInstallationState.HANDING_OVER_TO_ANOTHER_INSTALLATION, ActiveInstallationState.UNKNOWN -> ListenableWorker.Result.retry()
        ActiveInstallationState.NOT_THIS_INSTALLATION -> ListenableWorker.Result.success()
    }
}

private suspend fun ActiveInstallationStateProvider.runUntilStateChanges(
    work: suspend () -> ListenableWorker.Result,
): ListenableWorker.Result = coroutineScope {
    val workRun = async { work() }
    val stateChange = async { observeState().first { it != ActiveInstallationState.THIS_INSTALLATION } }

    select {
        workRun.onAwait { it }
        stateChange.onAwait { ListenableWorker.Result.retry() }
    }.also { coroutineContext.cancelChildren() }
}
