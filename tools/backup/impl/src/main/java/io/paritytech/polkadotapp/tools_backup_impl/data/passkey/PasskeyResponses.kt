package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_backup_impl.di.AttestationCbor
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAuthenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnExtensionOutputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRegistrationResponse
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.cbor.Cbor
import javax.inject.Inject

internal class PasskeyOutput(val passkeyId: PasskeyCredentialId, val prfOutput: ByteArray)

private const val PRF_OUTPUT_SIZE = 32

// authenticatorData = rpIdHash (32) | flags (1) | signCount (4) | AAGUID (16) | ...
private const val AAGUID_START = 37
private const val AAGUID_END = 53
private const val GOOGLE_PASSWORD_MANAGER_AAGUID = "ea9b8d664d011d213ce4b6b48cb575d4"

@OptIn(ExperimentalSerializationApi::class)
internal class PasskeyResponses @Inject constructor(
    @AttestationCbor private val cbor: Cbor,
) {
    fun registrationOutput(response: WebAuthnRegistrationResponse): Result<PasskeyOutput> {
        return runCancellableCatching { registrationAuthenticatorData(response.response) }
            .mapError { PasskeyError.Unavailable(it) }
            .flatMap(::requireGooglePasswordManager)
            .flatMap { passkeyOutput(response.id, response.clientExtensionResults) }
    }

    fun assertionOutput(response: WebAuthnAuthenticationResponse): Result<PasskeyOutput> {
        return passkeyOutput(response.id, response.clientExtensionResults)
    }

    private fun registrationAuthenticatorData(response: WebAuthnAttestationResponse): ByteArray? {
        return response.authenticatorData ?: response.attestationObject?.let { cbor.decodeAuthData(it) }
    }
}

private fun requireGooglePasswordManager(authenticatorData: ByteArray?): Result<Unit> {
    val aaguid = authenticatorData?.let(::aaguidHex)
    if (aaguid == GOOGLE_PASSWORD_MANAGER_AAGUID) return Result.success(Unit)

    return Result.failure(unavailableError("Expected the AAGUID $GOOGLE_PASSWORD_MANAGER_AAGUID, got $aaguid"))
}

private fun passkeyOutput(id: String, outputs: WebAuthnExtensionOutputs): Result<PasskeyOutput> {
    if (id.isEmpty()) return Result.failure(unavailableError("Expected a credential id, got none"))

    val prfOutput = outputs.prf?.results?.first

    return requirePrfOutput(prfOutput).map { output -> PasskeyOutput(PasskeyCredentialId(id), output) }
}

private fun requirePrfOutput(output: ByteArray?): Result<ByteArray> {
    if (output == null) return Result.failure(unavailableError("Expected a $PRF_OUTPUT_SIZE-byte PRF output, got none"))
    if (output.size == PRF_OUTPUT_SIZE) return Result.success(output)

    return Result.failure(unavailableError("Expected a $PRF_OUTPUT_SIZE-byte PRF output, got ${output.size} bytes"))
}

private fun aaguidHex(authenticatorData: ByteArray): String? {
    if (authenticatorData.size < AAGUID_END) return null

    return authenticatorData.copyOfRange(AAGUID_START, AAGUID_END).toHexString()
}

private fun unavailableError(message: String): PasskeyError {
    return PasskeyError.Unavailable(IllegalStateException(message))
}
