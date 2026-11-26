package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import com.google.gson.JsonObject
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.ByteString
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.encodeToByteArray
import java.util.Base64

internal const val CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZA"
internal val GPM_AAGUID = hexBytes("ea9b8d664d011d213ce4b6b48cb575d4")
internal val OTHER_AAGUID = hexBytes("d548826e79b4db40a3d811116f7e8349")

internal fun passkeyResponseJson(response: JsonObject, prfOutput: ByteArray?): String {
    val prf = JsonObject()
    prfOutput?.let { output -> prf.add("results", JsonObject().apply { addProperty("first", base64Url(output)) }) }

    return JsonObject().apply {
        addProperty("id", CREDENTIAL_ID)
        add("response", response)
        add("clientExtensionResults", JsonObject().apply { add("prf", prf) })
    }.toString()
}

internal fun authenticatorDataResponse(aaguid: ByteArray): JsonObject = JsonObject().apply {
    addProperty("authenticatorData", base64Url(authenticatorData(aaguid)))
}

@OptIn(ExperimentalSerializationApi::class)
internal fun attestationObjectResponse(aaguid: ByteArray): JsonObject {
    val attestation = TestAttestationObject(fmt = "none", attStmt = emptyMap(), authData = authenticatorData(aaguid))
    val attestationBytes = Cbor.encodeToByteArray(attestation)
    return JsonObject().apply { addProperty("attestationObject", base64Url(attestationBytes)) }
}

internal fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

internal fun hexBytes(hex: String): ByteArray = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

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
