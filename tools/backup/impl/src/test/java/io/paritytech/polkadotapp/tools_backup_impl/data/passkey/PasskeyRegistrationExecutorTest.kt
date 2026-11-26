package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import com.google.android.gms.fido.fido2.api.common.ErrorCode
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PasskeyRegistrationExecutorTest {
    @Test
    fun `FIDO2 NOT_ALLOWED_ERR is a cancellation`() {
        assertSame(PasskeyError.Cancelled, fido2RegistrationError(ErrorCode.NOT_ALLOWED_ERR, errorMessage = null))
    }

    @Test
    fun `FIDO2 NOT_SUPPORTED_ERR and SECURITY_ERR are unavailable`() {
        val codes = listOf(ErrorCode.NOT_SUPPORTED_ERR, ErrorCode.SECURITY_ERR)

        val errors = codes.map { fido2RegistrationError(it, errorMessage = null) }

        assertTrue("Expected only PasskeyError.Unavailable, got $errors", errors.all { it is PasskeyError.Unavailable })
    }

    @Test
    fun `every other FIDO2 error is transient`() {
        val permanentCodes = setOf(ErrorCode.NOT_ALLOWED_ERR, ErrorCode.NOT_SUPPORTED_ERR, ErrorCode.SECURITY_ERR)
        val otherCodes = ErrorCode.entries - permanentCodes

        val errors = otherCodes.map { fido2RegistrationError(it, errorMessage = null) }

        assertTrue("Expected only PasskeyError.Transient, got $errors", errors.all { it is PasskeyError.Transient })
    }
}
