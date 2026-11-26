package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.credentials.PrepareGetCredentialResponse
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_webauthn.MalformedWebAuthnResponseException
import io.paritytech.polkadotapp.tools_passkeys_webauthn.WebAuthnCredentialManager
import javax.inject.Inject
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal class PasskeyCredentials @Inject constructor(
    private val contextManager: ContextManager,
    private val registrationLauncher: PasskeyRegistrationLauncher,
    private val webAuthnCredentialManager: WebAuthnCredentialManager,
    private val requests: PasskeyRequests,
    private val responses: PasskeyResponses,
) {
    @OptIn(ExperimentalTime::class)
    suspend fun register(createdAt: Instant): Result<PasskeyOutput> {
        val options = requests.creationOptions(createdAt)

        return registrationLauncher.launch(options).flatMap(responses::registrationOutput)
    }

    suspend fun assertPasskey(allowed: PasskeyCredentialId?): Result<PasskeyOutput> {
        val options = requests.assertionOptions(allowed)

        return runCancellableCatching { contextManager.requireActivity() }
            .flatMap { activity -> webAuthnCredentialManager.getPasskey(activity, options) }
            .mapError(::credentialManagerError)
            .flatMap(responses::assertionOutput)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    suspend fun findPasskeyPresence(id: PasskeyCredentialId): Result<PasskeyPresence> {
        val options = requests.presenceOptions(id)

        return webAuthnCredentialManager.preparePasskey(options)
            .mapError(::credentialManagerError)
            .flatMap { response -> passkeyPresence(response, id) }
    }
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal fun passkeyPresence(
    response: PrepareGetCredentialResponse,
    id: PasskeyCredentialId,
): Result<PasskeyPresence> {
    val hasPasskey = response.hasCredentialResults(PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL)
    if (hasPasskey) return Result.success(PasskeyPresence.FOUND)
    if (!response.hasAuthenticationResults()) return Result.success(PasskeyPresence.MISSING)

    val cause = IllegalStateException("Passkey provider is locked; presence of ${id.base64Url} is unknown")
    return Result.failure(PasskeyError.Transient(cause))
}

internal fun credentialManagerError(error: Throwable): PasskeyError {
    return when (error) {
        is MalformedWebAuthnResponseException -> PasskeyError.Unavailable(error)
        is NoCredentialException -> PasskeyError.NotFound
        is GetCredentialCancellationException -> PasskeyError.Cancelled
        is GetCredentialUnsupportedException,
        is GetCredentialProviderConfigurationException -> PasskeyError.Unavailable(error)
        else -> PasskeyError.Transient(error)
    }
}
