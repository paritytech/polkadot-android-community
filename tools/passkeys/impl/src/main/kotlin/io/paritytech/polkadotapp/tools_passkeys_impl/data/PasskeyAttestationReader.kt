package io.paritytech.polkadotapp.tools_passkeys_impl.data

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAttestationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.di.AttestationCbor
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.ByteString
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray
import javax.inject.Inject

// authenticatorData = rpIdHash (32) | flags (1) | signCount (4) | AAGUID (16) | ...
private const val AAGUID_START = 37
private const val AAGUID_END = 53

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private class AttestationObject(
    @ByteString val authData: ByteArray,
)

@OptIn(ExperimentalSerializationApi::class)
internal fun createAttestationCbor(): Cbor = Cbor { ignoreUnknownKeys = true }

@OptIn(ExperimentalSerializationApi::class)
internal class PasskeyAttestationReader @Inject constructor(
    @AttestationCbor private val cbor: Cbor,
) {
    /** The hex AAGUID of the authenticator that made the passkey, or null when the response carries none. */
    fun aaguidHex(response: PasskeyAttestationResponse): Result<String?> {
        return runCancellableCatching { authenticatorData(response) }
            .mapError(::malformedAttestation)
            .map { authenticatorData -> authenticatorData?.let(::aaguidHex) }
    }

    private fun authenticatorData(response: PasskeyAttestationResponse): ByteArray? {
        response.authenticatorData?.let { return it }
        val attestationObject = response.attestationObject ?: return null

        return cbor.decodeFromByteArray<AttestationObject>(attestationObject).authData
    }
}

private fun aaguidHex(authenticatorData: ByteArray): String? {
    if (authenticatorData.size < AAGUID_END) return null

    return authenticatorData.copyOfRange(AAGUID_START, AAGUID_END).toHexString()
}

private fun malformedAttestation(error: Throwable): MalformedPasskeyResponseException {
    val failure = error::class.simpleName

    return MalformedPasskeyResponseException("Expected a CBOR attestation object with authData, got one that fails with $failure")
}
