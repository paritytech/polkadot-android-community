package io.paritytech.polkadotapp.tools_passkeys_impl.domain

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.annotation.ChecksSdkIntAtLeast
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeysService
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PrfPasskey
import io.paritytech.polkadotapp.tools_passkeys_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_impl.data.PasskeyAttestationReader
import io.paritytech.polkadotapp.tools_passkeys_impl.data.PasskeyCredentialManager
import io.paritytech.polkadotapp.tools_passkeys_impl.data.PasskeyFido2Registration
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAuthenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRegistrationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRelyingParty
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRequestOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.presence
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.prfAssertion
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.prfPasskey
import javax.inject.Inject

private const val RELYING_PARTY_NAME = "Polkadot App"

internal class PasskeysConfig(val rpId: String)

internal class RealPasskeysService @Inject constructor(
    private val config: PasskeysConfig,
    private val contextManager: ContextManager,
    private val fido2Registration: PasskeyFido2Registration,
    private val credentialManager: PasskeyCredentialManager,
    private val attestationReader: PasskeyAttestationReader,
) : PasskeysService {
    override fun isAvailable(): Boolean = config.rpId.isNotEmpty()

    override suspend fun registerPrfPasskey(name: String, prfSalt: ByteArray): Result<PrfPasskey> {
        val relyingParty = PasskeyRelyingParty(id = config.rpId, name = RELYING_PARTY_NAME)
        val options = PasskeyCreationOptions.prfPasskey(relyingParty, name, prfSalt)

        return currentActivity()
            .flatMap { activity -> registerWithFido2(activity, options) }
            .flatMap(::registeredPrfPasskey)
    }

    override suspend fun getPrfPasskey(allowedId: PasskeyId?, prfSalt: ByteArray): Result<PrfPasskey> {
        val options = PasskeyRequestOptions.prfAssertion(config.rpId, allowedId, prfSalt)

        return currentActivity()
            .flatMap { activity -> assertWithCredentialManager(activity, options) }
            .flatMap(::assertedPrfPasskey)
    }

    override suspend fun checkPrfPasskeyExists(id: PasskeyId): Result<Boolean> {
        if (!canCheckPrfPasskeyExists()) return Result.failure(silentCheckUnsupportedError())

        val options = PasskeyRequestOptions.presence(config.rpId, id)

        return credentialManager.preparePasskey(options)
            .mapError(::credentialManagerError)
            .flatMap { response -> passkeyExists(response, id) }
    }

    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun canCheckPrfPasskeyExists(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }

    private fun currentActivity(): Result<ComponentActivity> {
        return runCancellableCatching { contextManager.requireActivity() }
            .mapError { PasskeyError.Transient(it) }
    }

    private suspend fun registerWithFido2(
        activity: ComponentActivity,
        options: PasskeyCreationOptions,
    ): Result<PasskeyRegistrationResponse> {
        return fido2Registration.register(activity, options).mapError(::fido2RegistrationError)
    }

    private suspend fun assertWithCredentialManager(
        activity: ComponentActivity,
        options: PasskeyRequestOptions,
    ): Result<PasskeyAuthenticationResponse> {
        return credentialManager.getPasskey(activity, options).mapError(::credentialManagerError)
    }

    private fun registeredPrfPasskey(response: PasskeyRegistrationResponse): Result<PrfPasskey> {
        return attestationReader.aaguidHex(response.response)
            .mapError { PasskeyError.Unavailable(it) }
            .flatMap(::requireGooglePasswordManager)
            .flatMap { prfPasskey(response.id, response.clientExtensionResults) }
    }

    private fun assertedPrfPasskey(response: PasskeyAuthenticationResponse): Result<PrfPasskey> {
        return prfPasskey(response.id, response.clientExtensionResults)
    }
}

private fun silentCheckUnsupportedError(): PasskeyError {
    val sdkVersion = Build.VERSION.SDK_INT
    val cause = IllegalStateException("Silent passkey check needs API 34 or newer, running $sdkVersion")

    return PasskeyError.Unavailable(cause)
}
