package io.paritytech.polkadotapp.tools_passkeys_impl.data.model

private const val USER_VERIFIED_BIT = 0x04
private const val BACKUP_ELIGIBLE_BIT = 0x08

/** The authenticator that made a passkey, as its registration reports it. */
class RegisteredAuthenticator(val aaguidHex: String, val flags: AuthenticatorFlags)

@JvmInline
value class AuthenticatorFlags(private val bits: Int) {
    val isUserVerified: Boolean get() = bits and USER_VERIFIED_BIT != 0

    /** The passkey can sync to the user's other devices, so losing this phone doesn't lose it. */
    val isBackupEligible: Boolean get() = bits and BACKUP_ELIGIBLE_BIT != 0

    val hex: String get() = "0x%02x".format(bits)
}
