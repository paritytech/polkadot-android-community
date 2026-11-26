package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.ByteString
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private class AttestationObject(
    @ByteString val authData: ByteArray,
)

@OptIn(ExperimentalSerializationApi::class)
private val attestationCbor = Cbor { ignoreUnknownKeys = true }

@OptIn(ExperimentalSerializationApi::class)
internal fun authDataFromAttestationObject(attestationObject: ByteArray): ByteArray {
    return attestationCbor.decodeFromByteArray<AttestationObject>(attestationObject).authData
}
