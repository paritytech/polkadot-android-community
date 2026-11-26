package io.paritytech.polkadotapp.common.utils

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

abstract class ContractResultExecutor<I, O, T>(
    private val activity: ComponentActivity,
    private val contract: ActivityResultContract<I, O>,
) {
    protected abstract fun createInput(): I
    protected abstract fun handleResult(result: O): Result<T>

    suspend fun execute(): Result<T> = suspendCancellableCoroutine { continuation ->
        val unregistered = AtomicBoolean(false)
        lateinit var launcher: ActivityResultLauncher<I>
        val unregisterOnce = { if (unregistered.compareAndSet(false, true)) launcher.unregister() }

        launcher = activity.activityResultRegistry.register(UUID.randomUUID().toString(), contract) { output ->
            unregisterOnce()
            if (continuation.isActive) continuation.resume(handleResult(output))
        }
        continuation.invokeOnCancellation { unregisterOnce() }

        launcher.launch(createInput())
    }
}
