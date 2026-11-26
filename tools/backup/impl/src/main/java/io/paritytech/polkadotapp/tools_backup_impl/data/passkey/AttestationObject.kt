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
internal fun createAttestationCbor(): Cbor = Cbor { ignoreUnknownKeys = true }

@OptIn(ExperimentalSerializationApi::class)
internal fun Cbor.decodeAuthData(attestationObject: ByteArray): ByteArray {
    return decodeFromByteArray<AttestationObject>(attestationObject).authData
}
