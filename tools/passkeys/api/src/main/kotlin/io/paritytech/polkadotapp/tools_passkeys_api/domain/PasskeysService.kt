package io.paritytech.polkadotapp.tools_passkeys_api.domain

import io.paritytech.polkadotapp.tools_passkeys_api.domain.error.PasskeyError

/**
 * Google Password Manager passkeys of this app's relying party that evaluate the PRF extension.
 *
 * Failures are [PasskeyError]s.
 */
interface PasskeysService {
    /** False when no relying party is configured, which is always the case in vanilla builds. */
    fun isAvailable(): Boolean

    /** Shows the FIDO2 sheet and returns the new passkey, saved under [name], with its PRF output for [prfSalt]. */
    suspend fun registerPrfPasskey(name: String, prfSalt: ByteArray): Result<PrfPasskey>

    /** Shows the Credential Manager sheet for [allowedId], or for any passkey of this app when it is null. */
    suspend fun getPrfPasskey(allowedId: PasskeyId?, prfSalt: ByteArray): Result<PrfPasskey>

    /** Checks for the passkey [id] without UI. Fails unless [canCheckPrfPasskeyExists]. */
    suspend fun checkPrfPasskeyExists(id: PasskeyId): Result<Boolean>

    /** True on Android 14 and newer. */
    fun canCheckPrfPasskeyExists(): Boolean
}

class PrfPasskey(val id: PasskeyId, val prfOutput: ByteArray)

@JvmInline
value class PasskeyId(val base64Url: String)
