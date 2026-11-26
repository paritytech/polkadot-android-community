package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import android.app.PendingIntent
import com.google.android.gms.fido.fido2.Fido2ApiClient
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredentialCreationOptions
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_common.executeSuspend
import kotlinx.coroutines.withContext
import javax.inject.Inject

class PasskeyRegistrationLauncher @Inject constructor(
    private val contextManager: ContextManager,
    private val fido2ApiClient: Fido2ApiClient,
    private val coroutineDispatchers: CoroutineDispatchers,
) {
    suspend fun launch(registrationJson: String): Result<String> {
        return registrationIntent(registrationJson).flatMap { launchRegistration(it) }
    }

    private suspend fun registrationIntent(registrationJson: String): Result<PendingIntent> {
        return runCancellableCatching { PublicKeyCredentialCreationOptions(registrationJson) }
            .flatMap { fido2ApiClient.getRegisterPendingIntent(it).executeSuspend() }
            .mapError { PasskeyError.Unavailable(it) }
    }

    private suspend fun launchRegistration(registration: PendingIntent): Result<String> {
        return withContext(coroutineDispatchers.main) {
            runCancellableCatching { contextManager.requireActivity() }
                .flatMap { activity -> PasskeyRegistrationExecutor(activity, registration).execute() }
        }
    }
}
