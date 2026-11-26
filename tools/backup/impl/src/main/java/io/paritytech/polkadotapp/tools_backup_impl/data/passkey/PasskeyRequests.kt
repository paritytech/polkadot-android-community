package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.domain.model.Timestamp
import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestation
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAuthenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAuthenticatorSelection
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCredentialDescriptor
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCredentialParameters
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCredentialType
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnExtensionInputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnExtensionOutputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnPrfInputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnPrfValues
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRegistrationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRelyingParty
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequestOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequirement
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnUser
import java.security.SecureRandom
import javax.inject.Inject

class PasskeyConfig(val rpId: String, val prfSalt: ByteArray)

class PasskeyOutput(val passkeyId: PasskeyCredentialId, val prfOutput: ByteArray)

private const val WALLET_PRF_SALT_LABEL = "polkadot-app/wallet-entropy/v1"
private const val RELYING_PARTY_NAME = "Polkadot App"
private const val PASSKEY_NAME_PREFIX = "Polkadot App wallet · "
private const val CHALLENGE_SIZE = 32
private const val USER_ID_SIZE = 16
private const val PRF_OUTPUT_SIZE = 32
private const val ES256 = -7
private const val RS256 = -257
private const val TIMEOUT_MILLIS = 60_000L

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

    fun creationOptions(createdAt: Timestamp): WebAuthnCreationOptions {
        return WebAuthnCreationOptions(
            rp = WebAuthnRelyingParty(id = config.rpId, name = RELYING_PARTY_NAME),
            user = datedUser(createdAt),
            challenge = randomBytes(CHALLENGE_SIZE),
            pubKeyCredParams = listOf(publicKeyAlgorithm(ES256), publicKeyAlgorithm(RS256)),
            timeout = TIMEOUT_MILLIS,
            attestation = WebAuthnAttestation.NONE,
            authenticatorSelection = requiredAuthenticatorSelection(),
            extensions = prfExtension(),
        )
    }

    fun assertionOptions(allowed: PasskeyCredentialId?): WebAuthnRequestOptions {
        val allowCredentials = allowed?.let(::allowOnly)

        return requestOptions(WebAuthnRequirement.REQUIRED, allowCredentials, prfExtension())
    }

    fun presenceOptions(id: PasskeyCredentialId): WebAuthnRequestOptions {
        return requestOptions(WebAuthnRequirement.PREFERRED, allowOnly(id), extensions = null)
    }

    fun registrationOutput(response: WebAuthnRegistrationResponse): Result<PasskeyOutput> {
        return runCancellableCatching { registrationAuthenticatorData(response.response) }
            .mapError { PasskeyError.Unavailable(it) }
            .flatMap(::requireGooglePasswordManager)
            .flatMap { passkeyOutput(response.id, response.clientExtensionResults) }
    }

    fun assertionOutput(response: WebAuthnAuthenticationResponse): Result<PasskeyOutput> {
        return passkeyOutput(response.id, response.clientExtensionResults)
    }

    private fun datedUser(createdAt: Timestamp): WebAuthnUser {
        val name = PASSKEY_NAME_PREFIX + formatPasskeyDate(createdAt)
        return WebAuthnUser(id = randomBytes(USER_ID_SIZE), name = name, displayName = name)
    }

    private fun requestOptions(
        userVerification: WebAuthnRequirement,
        allowCredentials: List<WebAuthnCredentialDescriptor>?,
        extensions: WebAuthnExtensionInputs?,
    ): WebAuthnRequestOptions = WebAuthnRequestOptions(
        rpId = config.rpId,
        challenge = randomBytes(CHALLENGE_SIZE),
        timeout = TIMEOUT_MILLIS,
        userVerification = userVerification,
        allowCredentials = allowCredentials,
        extensions = extensions,
    )

    private fun prfExtension(): WebAuthnExtensionInputs {
        val eval = WebAuthnPrfValues(first = config.prfSalt)
        return WebAuthnExtensionInputs(prf = WebAuthnPrfInputs(eval))
    }

    private fun randomBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)
}

private fun allowOnly(id: PasskeyCredentialId): List<WebAuthnCredentialDescriptor> {
    return listOf(WebAuthnCredentialDescriptor(WebAuthnCredentialType.PUBLIC_KEY, id.base64Url))
}

private fun publicKeyAlgorithm(algorithm: Int): WebAuthnCredentialParameters {
    return WebAuthnCredentialParameters(WebAuthnCredentialType.PUBLIC_KEY, algorithm)
}

private fun requiredAuthenticatorSelection(): WebAuthnAuthenticatorSelection {
    return WebAuthnAuthenticatorSelection(
        residentKey = WebAuthnRequirement.REQUIRED,
        userVerification = WebAuthnRequirement.REQUIRED,
    )
}

private fun registrationAuthenticatorData(response: WebAuthnAttestationResponse): ByteArray? {
    return response.authenticatorData ?: response.attestationObject?.let(::authDataFromAttestationObject)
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
