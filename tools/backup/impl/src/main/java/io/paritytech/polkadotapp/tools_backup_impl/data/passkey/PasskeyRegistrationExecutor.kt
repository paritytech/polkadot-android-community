package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import android.app.PendingIntent
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.fido.Fido
import com.google.android.gms.fido.fido2.api.common.AuthenticatorErrorResponse
import com.google.android.gms.fido.fido2.api.common.ErrorCode
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredential
import io.paritytech.polkadotapp.common.utils.ContractResultExecutor
import io.paritytech.polkadotapp.common.utils.flatten
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError

internal class PasskeyRegistrationExecutor(
    activity: ComponentActivity,
    private val registration: PendingIntent,
) : ContractResultExecutor<IntentSenderRequest, ActivityResult, PublicKeyCredential>(
    activity,
    ActivityResultContracts.StartIntentSenderForResult(),
) {
    override fun createInput(): IntentSenderRequest = IntentSenderRequest.Builder(registration).build()

    override fun handleResult(result: ActivityResult): Result<PublicKeyCredential> {
        val data = result.data ?: return Result.failure(PasskeyError.Cancelled)

        return runCancellableCatching { registrationCredential(data) }
            .mapError { PasskeyError.Unavailable(it) }
            .flatten()
    }
}

// Deserializing a malformed extra throws; the caller reports that as Unavailable instead of crashing.
private fun registrationCredential(data: Intent): Result<PublicKeyCredential> {
    val errorBytes = data.getByteArrayExtra(Fido.FIDO2_KEY_ERROR_EXTRA)
    if (errorBytes != null) {
        val errorResponse = AuthenticatorErrorResponse.deserializeFromBytes(errorBytes)
        return Result.failure(errorResponse.toPasskeyError())
    }

    val credentialBytes = data.getByteArrayExtra(Fido.FIDO2_KEY_CREDENTIAL_EXTRA)
        ?: return Result.failure(PasskeyError.Cancelled)
    val credential = PublicKeyCredential.deserializeFromBytes(credentialBytes)
    val errorResponse = credential.response as? AuthenticatorErrorResponse
    if (errorResponse != null) return Result.failure(errorResponse.toPasskeyError())

    return Result.success(credential)
}

private fun AuthenticatorErrorResponse.toPasskeyError(): PasskeyError {
    return fido2RegistrationError(errorCode, errorMessage)
}

internal fun fido2RegistrationError(errorCode: ErrorCode, errorMessage: String?): PasskeyError {
    val cause = IllegalStateException("FIDO2 registration failed with $errorCode: $errorMessage")

    return when (errorCode) {
        ErrorCode.NOT_ALLOWED_ERR -> PasskeyError.Cancelled
        ErrorCode.NOT_SUPPORTED_ERR, ErrorCode.SECURITY_ERR -> PasskeyError.Unavailable(cause)
        else -> PasskeyError.Transient(cause)
    }
}
