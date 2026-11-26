package io.paritytech.polkadotapp.tools_backup_api.domain

import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError

/**
 * Derives the wallet from a Google Password Manager passkey: the PRF output for a fixed salt becomes
 * the BIP39 entropy, so the same passkey gives the same wallet on every device.
 *
 * Failures are [PasskeyError]s.
 */
interface WalletPasskeysService {
    /** False when no passkey domain is configured, which is always the case in vanilla builds. */
    fun isAvailable(): Boolean

    /** Shows the FIDO2 sheet; the new passkey lands in Google Password Manager, named with its creation date. */
    suspend fun createWalletPasskey(): Result<PasskeyWallet>

    /** Shows the Credential Manager sheet listing every Polkadot App passkey. */
    suspend fun recoverWalletFromPasskey(): Result<PasskeyWallet>

    /** Shows the Credential Manager sheet for the passkey [id] only. */
    suspend fun deriveWalletFromPasskey(id: PasskeyCredentialId): Result<PasskeyWallet>

    /** Checks for the passkey [id] without UI. Fails unless [canFindPasskeySilently]. */
    suspend fun findPasskeySilently(id: PasskeyCredentialId): Result<PasskeyPresence>

    /** True on Android 14 and newer. */
    fun canFindPasskeySilently(): Boolean
}

class PasskeyWallet(
    val passkeyId: PasskeyCredentialId,
    /** BIP39 entropy of a 12-word phrase. */
    val entropy: ByteArray,
)

@JvmInline
value class PasskeyCredentialId(val base64Url: String)

enum class PasskeyPresence { FOUND, MISSING }
