package io.paritytech.polkadotapp.feature_backup_impl.presentation.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

// Runs the action only while the screen is in state T and switches to the loading state before anything
// suspends, so a second tap finds the loading state and is dropped instead of opening a second system sheet.
// The action sets the state it ends in.
internal inline fun <S : Any, reified T : S> MutableStateFlow<S>.ensureState(
    scope: CoroutineScope,
    loading: (T) -> S,
    noinline action: suspend (T) -> Unit,
) {
    val current = value as? T ?: return
    if (!compareAndSet(current, loading(current))) return

    scope.launch { action(current) }
}
