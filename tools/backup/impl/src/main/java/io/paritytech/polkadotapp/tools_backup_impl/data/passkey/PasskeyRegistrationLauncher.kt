package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import android.app.PendingIntent
import com.google.android.gms.fido.fido2.Fido2ApiClient
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredential
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.utils.ActivityResultLostException
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.mapErrorInstance
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_common.executeSuspend
import io.paritytech.polkadotapp.tools_passkeys_webauthn.WebAuthnFido2Requests
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRegistrationResponse
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class PasskeyRegistrationLauncher @Inject constructor(
    private val contextManager: ContextManager,
    private val fido2ApiClient: Fido2ApiClient,
    private val fido2Requests: WebAuthnFido2Requests,
    private val coroutineDispatchers: CoroutineDispatchers,
) {
    suspend fun launch(options: WebAuthnCreationOptions): Result<WebAuthnRegistrationResponse> {
        return registrationIntent(options)
            .flatMap { launchRegistration(it) }
            .flatMap(::decodeRegistration)
    }

    private suspend fun registrationIntent(options: WebAuthnCreationOptions): Result<PendingIntent> {
        return fido2Requests.creationOptions(options)
            .flatMap { fido2ApiClient.getRegisterPendingIntent(it).executeSuspend() }
            .mapError { PasskeyError.Unavailable(it) }
    }

    private suspend fun launchRegistration(registration: PendingIntent): Result<PublicKeyCredential> {
        return withContext(coroutineDispatchers.main) {
            runCancellableCatching { contextManager.requireActivity() }
                .flatMap { activity -> PasskeyRegistrationExecutor(activity, registration).execute() }
                .mapErrorInstance<_, ActivityResultLostException> { PasskeyError.Transient(it) }
        }
    }

    private fun decodeRegistration(credential: PublicKeyCredential): Result<WebAuthnRegistrationResponse> {
        return fido2Requests.decodeRegistration(credential).mapError { PasskeyError.Unavailable(it) }
    }
}
