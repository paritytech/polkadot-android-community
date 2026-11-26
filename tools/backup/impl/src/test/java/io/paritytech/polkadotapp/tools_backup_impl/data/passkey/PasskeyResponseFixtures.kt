package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAuthenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnExtensionOutputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnPrfOutputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnPrfValues
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRegistrationResponse
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.ByteString
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.encodeToByteArray
import java.util.Base64

internal const val CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZA"
internal val GPM_AAGUID = hexBytes("ea9b8d664d011d213ce4b6b48cb575d4")
internal val OTHER_AAGUID = hexBytes("d548826e79b4db40a3d811116f7e8349")

internal fun registrationResponse(
    response: WebAuthnAttestationResponse,
    prfOutput: ByteArray?,
): WebAuthnRegistrationResponse {
    return WebAuthnRegistrationResponse(CREDENTIAL_ID, response, extensionOutputs(prfOutput))
}

internal fun authenticationResponse(id: String, prfOutput: ByteArray?): WebAuthnAuthenticationResponse {
    return WebAuthnAuthenticationResponse(id, extensionOutputs(prfOutput))
}

internal fun authenticatorDataResponse(aaguid: ByteArray): WebAuthnAttestationResponse {
    return WebAuthnAttestationResponse(authenticatorData = authenticatorData(aaguid), attestationObject = null)
}

@OptIn(ExperimentalSerializationApi::class)
internal fun attestationObjectResponse(aaguid: ByteArray): WebAuthnAttestationResponse {
    val attestation = TestAttestationObject(fmt = "none", attStmt = emptyMap(), authData = authenticatorData(aaguid))
    val attestationBytes = Cbor.encodeToByteArray(attestation)
    return WebAuthnAttestationResponse(authenticatorData = null, attestationObject = attestationBytes)
}

internal fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

internal fun hexBytes(hex: String): ByteArray = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

private fun extensionOutputs(prfOutput: ByteArray?): WebAuthnExtensionOutputs {
    val results = prfOutput?.let(::WebAuthnPrfValues)
    return WebAuthnExtensionOutputs(WebAuthnPrfOutputs(results))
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
