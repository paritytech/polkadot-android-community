package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.paritytech.polkadotapp.common.utils.blake2b256
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestation
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAuthenticatorSelection
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCredentialDescriptor
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCredentialParameters
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCredentialType
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnExtensionInputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnPrfInputs
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnPrfValues
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRelyingParty
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequestOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequirement
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnUser
import java.security.SecureRandom
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

internal class PasskeyConfig(val rpId: String, val prfSalt: ByteArray)

private const val WALLET_PRF_SALT_LABEL = "polkadot-app/wallet-entropy/v1"
private const val RELYING_PARTY_NAME = "Polkadot App"
private const val PASSKEY_NAME_PREFIX = "Polkadot App wallet · "
private const val CHALLENGE_SIZE = 32
private const val USER_ID_SIZE = 16
private const val ES256 = -7
private const val RS256 = -257
private val REQUEST_TIMEOUT = 60.seconds

internal fun walletPasskeyConfig(rpId: String): PasskeyConfig {
    val prfSalt = WALLET_PRF_SALT_LABEL.encodeToByteArray().blake2b256()
    return PasskeyConfig(rpId, prfSalt)
}

@OptIn(ExperimentalTime::class)
internal class PasskeyRequests @Inject constructor(
    private val config: PasskeyConfig,
) {
    private val random = SecureRandom()

    fun creationOptions(createdAt: Instant): WebAuthnCreationOptions {
        return WebAuthnCreationOptions(
            rp = WebAuthnRelyingParty(id = config.rpId, name = RELYING_PARTY_NAME),
            user = datedUser(createdAt),
            challenge = randomBytes(CHALLENGE_SIZE),
            pubKeyCredParams = listOf(publicKeyAlgorithm(ES256), publicKeyAlgorithm(RS256)),
            timeout = REQUEST_TIMEOUT.inWholeMilliseconds,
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

    private fun datedUser(createdAt: Instant): WebAuthnUser {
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
        timeout = REQUEST_TIMEOUT.inWholeMilliseconds,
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
