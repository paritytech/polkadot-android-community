package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.domain.model.Timestamp
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject

class PasskeyConfig(val rpId: String, val prfSalt: ByteArray)

class PasskeyOutput(val passkeyId: PasskeyCredentialId, val prfOutput: ByteArray)

private const val WALLET_PRF_SALT_LABEL = "polkadot-app/wallet-entropy/v1"
private const val PASSKEY_NAME_PREFIX = "Polkadot App wallet · "
private const val CHALLENGE_SIZE = 32
private const val USER_ID_SIZE = 16
private const val PRF_OUTPUT_SIZE = 32
private const val ES256 = -7
private const val RS256 = -257
private const val TIMEOUT_MILLIS = 60_000

// authenticatorData = rpIdHash (32) | flags (1) | signCount (4) | AAGUID (16) | ...
private const val AAGUID_START = 37
private const val AAGUID_END = 53
private const val GOOGLE_PASSWORD_MANAGER_AAGUID = "ea9b8d664d011d213ce4b6b48cb575d4"

fun walletPasskeyConfig(rpId: String): PasskeyConfig {
    val prfSalt = WALLET_PRF_SALT_LABEL.encodeToByteArray().blake2b256()
    return PasskeyConfig(rpId, prfSalt)
}

class PasskeyRequests @Inject constructor(
    private val config: PasskeyConfig,
) {
    private val random = SecureRandom()

    fun registrationJson(createdAt: Timestamp): String {
        return JsonObject().apply {
            addProperty("challenge", randomBytes(CHALLENGE_SIZE).encodeBase64Url())
            add("rp", relyingParty())
            add("user", datedUser(createdAt))
            add("pubKeyCredParams", publicKeyAlgorithms())
            addProperty("timeout", TIMEOUT_MILLIS)
            addProperty("attestation", "none")
            add("authenticatorSelection", requiredAuthenticatorSelection())
            add("extensions", prfExtension())
        }.toString()
    }

    fun assertionJson(allowed: PasskeyCredentialId?): String {
        val request = assertionRequest(userVerification = "required")
        if (allowed != null) request.add("allowCredentials", allowedCredentials(allowed))
        request.add("extensions", prfExtension())
        return request.toString()
    }

    fun presenceJson(id: PasskeyCredentialId): String {
        val request = assertionRequest(userVerification = "preferred")
        request.add("allowCredentials", allowedCredentials(id))
        return request.toString()
    }

    fun parseRegistration(json: String): Result<PasskeyOutput> {
        return readPasskeyResponse(json).flatMap(::toRegistrationOutput)
    }

    fun parseAssertion(json: String): Result<PasskeyOutput> {
        return readPasskeyResponse(json).flatMap(::toPasskeyOutput)
    }

    private fun datedUser(createdAt: Timestamp): JsonObject {
        val name = PASSKEY_NAME_PREFIX + formatPasskeyDate(createdAt)
        return JsonObject().apply {
            addProperty("id", randomBytes(USER_ID_SIZE).encodeBase64Url())
            addProperty("name", name)
            addProperty("displayName", name)
        }
    }

    private fun assertionRequest(userVerification: String): JsonObject = JsonObject().apply {
        addProperty("challenge", randomBytes(CHALLENGE_SIZE).encodeBase64Url())
        addProperty("rpId", config.rpId)
        addProperty("userVerification", userVerification)
        addProperty("timeout", TIMEOUT_MILLIS)
    }

    private fun prfExtension(): JsonObject {
        val eval = JsonObject().apply { addProperty("first", config.prfSalt.encodeBase64Url()) }
        val prf = JsonObject().apply { add("eval", eval) }
        return JsonObject().apply { add("prf", prf) }
    }

    private fun relyingParty(): JsonObject = JsonObject().apply {
        addProperty("id", config.rpId)
        addProperty("name", "Polkadot App")
    }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)
}

private class PasskeyResponse(
    val id: String?,
    val authenticatorData: ByteArray?,
    val prfOutput: ByteArray?,
)

private fun allowedCredentials(id: PasskeyCredentialId): JsonArray {
    val allowedCredential = JsonObject().apply {
        addProperty("type", "public-key")
        addProperty("id", id.base64Url)
    }
    return JsonArray().apply { add(allowedCredential) }
}

private fun publicKeyAlgorithms(): JsonArray = JsonArray().apply {
    add(publicKeyAlgorithm(ES256))
    add(publicKeyAlgorithm(RS256))
}

private fun publicKeyAlgorithm(algorithm: Int): JsonObject = JsonObject().apply {
    addProperty("type", "public-key")
    addProperty("alg", algorithm)
}

private fun requiredAuthenticatorSelection(): JsonObject = JsonObject().apply {
    addProperty("residentKey", "required")
    addProperty("userVerification", "required")
}

private fun toRegistrationOutput(response: PasskeyResponse): Result<PasskeyOutput> {
    return requireGooglePasswordManager(response.authenticatorData).flatMap { toPasskeyOutput(response) }
}

private fun toPasskeyOutput(response: PasskeyResponse): Result<PasskeyOutput> {
    val id = response.id ?: return Result.failure(unavailableError("Expected a credential id, got none"))

    return requirePrfOutput(response.prfOutput).map { prfOutput -> PasskeyOutput(PasskeyCredentialId(id), prfOutput) }
}

private fun requirePrfOutput(output: ByteArray?): Result<ByteArray> {
    if (output == null) return Result.failure(unavailableError("Expected a $PRF_OUTPUT_SIZE-byte PRF output, got none"))
    if (output.size == PRF_OUTPUT_SIZE) return Result.success(output)

    return Result.failure(unavailableError("Expected a $PRF_OUTPUT_SIZE-byte PRF output, got ${output.size} bytes"))
}

private fun requireGooglePasswordManager(authenticatorData: ByteArray?): Result<Unit> {
    val aaguid = authenticatorData?.let(::aaguidHex)
    if (aaguid == GOOGLE_PASSWORD_MANAGER_AAGUID) return Result.success(Unit)

    return Result.failure(unavailableError("Expected the AAGUID $GOOGLE_PASSWORD_MANAGER_AAGUID, got $aaguid"))
}

private fun readPasskeyResponse(json: String): Result<PasskeyResponse> {
    return runCancellableCatching {
        val credential = JsonParser.parseString(json).asJsonObject
        val prfResults = credential.objectAt("clientExtensionResults", "prf", "results")
        PasskeyResponse(
            id = credential.stringAt("id"),
            authenticatorData = registrationAuthenticatorData(credential),
            prfOutput = prfResults?.stringAt("first")?.decodeBase64Url(),
        )
    }.mapError { PasskeyError.Unavailable(it) }
}

private fun registrationAuthenticatorData(credential: JsonObject): ByteArray? {
    val response = credential.objectAt("response") ?: return null
    val authenticatorData = response.stringAt("authenticatorData")?.decodeBase64Url()

    return authenticatorData ?: response.stringAt("attestationObject")
        ?.decodeBase64Url()
        ?.let(::authDataFromAttestationObject)
}

private fun aaguidHex(authenticatorData: ByteArray): String? {
    if (authenticatorData.size < AAGUID_END) return null

    return authenticatorData.copyOfRange(AAGUID_START, AAGUID_END).toHexString()
}

private fun JsonObject.objectAt(vararg path: String): JsonObject? {
    return path.fold<String, JsonObject?>(this) { current, key -> current?.get(key)?.takeIf { it.isJsonObject }?.asJsonObject }
}

private fun JsonObject.stringAt(key: String): String? {
    return get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotEmpty() }
}

private fun unavailableError(message: String): PasskeyError {
    return PasskeyError.Unavailable(IllegalStateException(message))
}

private fun ByteArray.encodeBase64Url(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(this)

private fun String.decodeBase64Url(): ByteArray = Base64.getUrlDecoder().decode(this)
