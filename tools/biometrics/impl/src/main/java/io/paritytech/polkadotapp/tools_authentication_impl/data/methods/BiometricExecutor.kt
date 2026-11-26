package io.paritytech.polkadotapp.tools_authentication_impl.data.methods

import android.content.Intent
import androidx.activity.result.ActivityResult
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.utils.ActivityResultExecutor
import io.paritytech.polkadotapp.tools_authentication_api.domain.AuthenticationCancelledException
import io.paritytech.polkadotapp.tools_authentication_api.domain.DeviceLockStatus
import io.paritytech.polkadotapp.tools_authentication_api.domain.screenLockSettingsIntent

class BiometricExecutor(
    contextManager: ContextManager,
    private val deviceLockStatus: DeviceLockStatus,
) : ActivityResultExecutor<Unit>(contextManager.requireActivity()) {
    override fun createIntent(): Intent = screenLockSettingsIntent()

    override fun handleResult(result: ActivityResult): Result<Unit> {
        return if (deviceLockStatus.isDeviceSecure()) {
            Result.success(Unit)
        } else {
            Result.failure(AuthenticationCancelledException("Cannot use the app without device lock set"))
        }
    }
}
