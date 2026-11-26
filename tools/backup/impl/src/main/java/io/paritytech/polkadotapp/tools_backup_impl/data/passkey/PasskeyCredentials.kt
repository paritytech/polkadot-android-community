package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PrepareGetCredentialResponse
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import io.paritytech.polkadotapp.common.domain.model.Timestamp
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import javax.inject.Inject

class PasskeyCredentials @Inject constructor(
    private val contextManager: ContextManager,
    private val registrationLauncher: PasskeyRegistrationLauncher,
    private val credentialManager: CredentialManager,
    private val requests: PasskeyRequests,
) {
    suspend fun register(createdAt: Timestamp): Result<PasskeyOutput> {
        val registrationJson = requests.registrationJson(createdAt)

        return registrationLauncher.launch(registrationJson).flatMap(requests::parseRegistration)
    }

    suspend fun assert(allowed: PasskeyCredentialId?): Result<PasskeyOutput> {
        val assertionOption = GetPublicKeyCredentialOption(requests.assertionJson(allowed))
        val request = GetCredentialRequest(listOf(assertionOption))

        return runCancellableCatching { credentialManager.getCredential(contextManager.requireActivity(), request) }
            .mapError(::credentialManagerError)
            .map { response -> authenticationResponseJson(response.credential) }
            .flatMap(requests::parseAssertion)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    suspend fun prepare(id: PasskeyCredentialId): Result<PasskeyPresence> {
        val presenceOption = GetPublicKeyCredentialOption(requests.presenceJson(id))
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(presenceOption)
            .setPreferImmediatelyAvailableCredentials(true)
            .build()

        return runCancellableCatching { credentialManager.prepareGetCredential(request) }
            .mapError(::credentialManagerError)
            .flatMap { response -> passkeyPresence(response, id) }
    }
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal fun passkeyPresence(response: PrepareGetCredentialResponse, id: PasskeyCredentialId): Result<PasskeyPresence> {
    if (response.hasCredentialResults(PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL)) return Result.success(PasskeyPresence.FOUND)
    if (!response.hasAuthenticationResults()) return Result.success(PasskeyPresence.MISSING)

    val cause = IllegalStateException("Passkey provider is locked; presence of ${id.base64Url} is unknown")
    return Result.failure(PasskeyError.Transient(cause))
}

internal fun credentialManagerError(error: Throwable): PasskeyError {
    return when (error) {
        is NoCredentialException -> PasskeyError.NotFound
        is GetCredentialCancellationException -> PasskeyError.Cancelled
        is GetCredentialUnsupportedException, is GetCredentialProviderConfigurationException -> PasskeyError.Unavailable(error)
        else -> PasskeyError.Transient(error)
    }
}

private fun authenticationResponseJson(credential: Credential): String {
    return (credential as? PublicKeyCredential)?.authenticationResponseJson.orEmpty()
}
