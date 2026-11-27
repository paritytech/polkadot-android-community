package io.paritytech.polkadotapp.tools_passkeys_impl.data.model

import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import kotlinx.serialization.Serializable

@Serializable
class PasskeyRequestOptions(
    val rpId: String,
    val challenge: Base64UrlBytes,
    val timeout: Long,
    val userVerification: PasskeyRequirement,
    val allowCredentials: List<PasskeyCredentialDescriptor>?,
    val extensions: PasskeyExtensionInputs?,
) {
    companion object
}

@Serializable
class PasskeyCredentialDescriptor(val type: PasskeyCredentialType, val id: String)

/** A user-verified assertion by [allowedId], or by any passkey of [rpId] when it is null, evaluating PRF for [prfSalt]. */
fun PasskeyRequestOptions.Companion.prfAssertion(
    rpId: String,
    allowedId: PasskeyId?,
    prfSalt: ByteArray,
): PasskeyRequestOptions = PasskeyRequestOptions(
    rpId = rpId,
    challenge = randomChallenge(),
    timeout = PASSKEY_REQUEST_TIMEOUT.inWholeMilliseconds,
    userVerification = PasskeyRequirement.REQUIRED,
    allowCredentials = allowedId?.let(::allowOnly),
    extensions = PasskeyExtensionInputs.prf(prfSalt),
)

/** Asks for [id] only, without PRF, so a provider can answer without user verification. */
fun PasskeyRequestOptions.Companion.presence(rpId: String, id: PasskeyId): PasskeyRequestOptions {
    return PasskeyRequestOptions(
        rpId = rpId,
        challenge = randomChallenge(),
        timeout = PASSKEY_REQUEST_TIMEOUT.inWholeMilliseconds,
        userVerification = PasskeyRequirement.PREFERRED,
        allowCredentials = allowOnly(id),
        extensions = null,
    )
}

private fun allowOnly(id: PasskeyId): List<PasskeyCredentialDescriptor> {
    return listOf(PasskeyCredentialDescriptor(PasskeyCredentialType.PUBLIC_KEY, id.base64Url))
}
