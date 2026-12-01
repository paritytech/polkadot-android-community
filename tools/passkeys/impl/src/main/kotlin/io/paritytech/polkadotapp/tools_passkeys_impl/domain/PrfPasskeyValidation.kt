package io.paritytech.polkadotapp.tools_passkeys_impl.domain

import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PrfPasskey
import io.paritytech.polkadotapp.tools_passkeys_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyAuthenticatorAttachment
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyExtensionOutputs

private const val PRF_OUTPUT_SIZE = 32
private const val GOOGLE_PASSWORD_MANAGER_AAGUID = "ea9b8d664d011d213ce4b6b48cb575d4"

internal fun requireGooglePasswordManager(aaguidHex: String?): Result<Unit> {
    if (aaguidHex == GOOGLE_PASSWORD_MANAGER_AAGUID) return Result.success(Unit)

    return Result.failure(unavailableError("Expected the AAGUID $GOOGLE_PASSWORD_MANAGER_AAGUID, got $aaguidHex"))
}

// A passkey saved on another device would sync to that device's Google account, not to this phone's.
// Play services may leave the attachment out, so only an explicit cross-platform one is refused.
internal fun requirePlatformAuthenticator(attachment: PasskeyAuthenticatorAttachment?): Result<Unit> {
    if (attachment != PasskeyAuthenticatorAttachment.CROSS_PLATFORM) return Result.success(Unit)

    return Result.failure(unavailableError("Expected a passkey on this phone, got one on a cross-platform authenticator"))
}

internal fun prfPasskey(id: String, outputs: PasskeyExtensionOutputs): Result<PrfPasskey> {
    if (id.isEmpty()) return Result.failure(unavailableError("Expected a credential id, got none"))

    val prfOutput = outputs.prf?.results?.first

    return requirePrfOutput(prfOutput).map { output -> PrfPasskey(PasskeyId(id), output) }
}

private fun requirePrfOutput(output: ByteArray?): Result<ByteArray> {
    if (output == null) return Result.failure(unavailableError("Expected a $PRF_OUTPUT_SIZE-byte PRF output, got none"))
    if (output.size == PRF_OUTPUT_SIZE) return Result.success(output)

    return Result.failure(unavailableError("Expected a $PRF_OUTPUT_SIZE-byte PRF output, got ${output.size} bytes"))
}

private fun unavailableError(message: String): PasskeyError {
    return PasskeyError.Unavailable(IllegalStateException(message))
}
