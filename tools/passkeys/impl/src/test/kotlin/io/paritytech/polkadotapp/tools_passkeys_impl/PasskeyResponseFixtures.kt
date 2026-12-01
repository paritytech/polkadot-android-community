package io.paritytech.polkadotapp.tools_passkeys_impl

import io.novasama.substrate_sdk_android.extensions.fromHex
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAttestationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAuthenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAuthenticatorAttachment
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyExtensionOutputs
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyPrfOutputs
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyPrfValues
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRegistrationResponse
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.ByteString
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.encodeToByteArray
import java.util.Base64

internal const val CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZA"
internal val GPM_AAGUID = "ea9b8d664d011d213ce4b6b48cb575d4".fromHex()

internal fun registrationResponse(
    response: PasskeyAttestationResponse,
    prfOutput: ByteArray?,
    attachment: PasskeyAuthenticatorAttachment?,
): PasskeyRegistrationResponse {
    return PasskeyRegistrationResponse(CREDENTIAL_ID, response, attachment, extensionOutputs(prfOutput))
}

internal fun authenticationResponse(id: String, prfOutput: ByteArray?): PasskeyAuthenticationResponse {
    return PasskeyAuthenticationResponse(id, extensionOutputs(prfOutput))
}

internal fun authenticatorDataResponse(aaguid: ByteArray): PasskeyAttestationResponse {
    return PasskeyAttestationResponse(authenticatorData = authenticatorData(aaguid), attestationObject = null)
}

@OptIn(ExperimentalSerializationApi::class)
internal fun attestationObjectResponse(aaguid: ByteArray): PasskeyAttestationResponse {
    val attestation = TestAttestationObject(fmt = "none", attStmt = emptyMap(), authData = authenticatorData(aaguid))
    val attestationBytes = Cbor.encodeToByteArray(attestation)
    return PasskeyAttestationResponse(authenticatorData = null, attestationObject = attestationBytes)
}

internal fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

internal fun extensionOutputs(prfOutput: ByteArray?): PasskeyExtensionOutputs {
    val results = prfOutput?.let(::PasskeyPrfValues)
    return PasskeyExtensionOutputs(PasskeyPrfOutputs(results))
}

private fun authenticatorData(aaguid: ByteArray): ByteArray {
    val rpIdHashFlagsAndSignCount = ByteArray(37)
    val credentialIdLength = ByteArray(2)
    return rpIdHashFlagsAndSignCount + aaguid + credentialIdLength
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
private class TestAttestationObject(
    val fmt: String,
    val attStmt: Map<String, String>,
    @ByteString val authData: ByteArray,
)
