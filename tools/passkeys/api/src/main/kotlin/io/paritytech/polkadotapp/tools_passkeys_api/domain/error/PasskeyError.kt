package io.paritytech.polkadotapp.tools_passkeys_api.domain.error

import io.paritytech.polkadotapp.common.domain.errors.UserCancellation

sealed class PasskeyError : Exception() {
    /** This phone can't make or read the passkey; a retry won't help. */
    class Unavailable(override val cause: Throwable?) : PasskeyError()

    object Cancelled : PasskeyError(), UserCancellation

    object NotFound : PasskeyError()

    /** A timeout, a network error or an unknown failure; worth a retry. */
    class Transient(override val cause: Throwable) : PasskeyError()
}
