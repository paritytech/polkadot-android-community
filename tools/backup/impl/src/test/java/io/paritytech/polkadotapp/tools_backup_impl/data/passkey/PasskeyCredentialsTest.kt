package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import androidx.activity.ComponentActivity
import androidx.credentials.PrepareGetCredentialResponse
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.fido.fido2.api.common.ErrorCode
import io.mockk.Called
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_webauthn.MalformedWebAuthnResponseException
import io.paritytech.polkadotapp.tools_passkeys_webauthn.WebAuthnCredentialManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CREATED_AT = 1_795_694_400_000L

class PasskeyCredentialsTest {
    private val passkeyId = PasskeyCredentialId(CREDENTIAL_ID)
    private val prfOutput = ByteArray(32) { 9 }

    private val activity = mockk<ComponentActivity>()
    private val contextManager = mockk<ContextManager> {
        every { requireActivity() } returns activity
    }
    private val registrationLauncher = mockk<PasskeyRegistrationLauncher>()
    private val webAuthnCredentialManager = mockk<WebAuthnCredentialManager>()
    private val credentials = PasskeyCredentials(
        contextManager = contextManager,
        registrationLauncher = registrationLauncher,
        webAuthnCredentialManager = webAuthnCredentialManager,
        requests = PasskeyRequests(walletPasskeyConfig("wallet.example.org")),
    )

    @Test
    fun `registration returns the new passkey and its PRF output`() = runTest {
        withRegistrationResponse(prfOutput)

        val output = credentials.register(CREATED_AT).getOrThrow()

        assertEquals(passkeyId, output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    @Test
    fun `registration without a PRF output is unavailable and asks for no assertion`() = runTest {
        withRegistrationResponse(prfOutput = null)

        val error = credentials.register(CREATED_AT).exceptionOrNull()

        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
        verify { webAuthnCredentialManager wasNot Called }
    }

    @Test
    fun `assertion returns the responding passkey and its PRF output`() = runTest {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput)
        coEvery { webAuthnCredentialManager.getPasskey(activity, any()) } returns Result.success(response)

        val output = credentials.assert(passkeyId).getOrThrow()

        assertEquals(passkeyId, output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    @Test
    fun `an assertion response that cannot be read is unavailable`() = runTest {
        val malformed = MalformedWebAuthnResponseException("Expected a WebAuthn response, got none")
        coEvery { webAuthnCredentialManager.getPasskey(activity, any()) } returns Result.failure(malformed)

        val error = credentials.assert(allowed = null).exceptionOrNull()

        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
    }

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

    @Test
    fun `no credential means the passkey was not found`() {
        assertSame(PasskeyError.NotFound, credentialManagerError(NoCredentialException()))
    }

    @Test
    fun `a cancelled credential request is a cancellation`() {
        assertSame(PasskeyError.Cancelled, credentialManagerError(GetCredentialCancellationException()))
    }

    @Test
    fun `an unsupported or unconfigured credential provider is unavailable`() {
        val failures = listOf(GetCredentialUnsupportedException(), GetCredentialProviderConfigurationException())

        val errors = failures.map(::credentialManagerError)

        assertTrue("Expected only PasskeyError.Unavailable, got $errors", errors.all { it is PasskeyError.Unavailable })
    }

    @Test
    fun `any other credential failure is transient`() {
        val failures = listOf(GetCredentialUnknownException(), GetCredentialInterruptedException(), IllegalStateException())

        val errors = failures.map(::credentialManagerError)

        assertTrue("Expected only PasskeyError.Transient, got $errors", errors.all { it is PasskeyError.Transient })
    }

    @Test
    fun `a passkey among the credential results is found`() {
        val response = prepareResponse(hasPasskeyResults = true, hasAuthenticationResults = false)

        assertEquals(PasskeyPresence.FOUND, passkeyPresence(response, passkeyId).getOrThrow())
    }

    @Test
    fun `no passkey and no locked provider means the passkey is missing`() {
        val response = prepareResponse(hasPasskeyResults = false, hasAuthenticationResults = false)

        assertEquals(PasskeyPresence.MISSING, passkeyPresence(response, passkeyId).getOrThrow())
    }

    @Test
    fun `a locked provider leaves the presence unknown`() {
        val response = prepareResponse(hasPasskeyResults = false, hasAuthenticationResults = true)

        val error = passkeyPresence(response, passkeyId).exceptionOrNull()

        assertTrue("Expected PasskeyError.Transient, got $error", error is PasskeyError.Transient)
    }

    private fun withRegistrationResponse(prfOutput: ByteArray?) {
        val response = registrationResponse(authenticatorDataResponse(GPM_AAGUID), prfOutput)
        coEvery { registrationLauncher.launch(any()) } returns Result.success(response)
    }

    private fun prepareResponse(hasPasskeyResults: Boolean, hasAuthenticationResults: Boolean): PrepareGetCredentialResponse {
        val response = mockk<PrepareGetCredentialResponse>()
        every { response.hasCredentialResults(PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL) } returns hasPasskeyResults
        every { response.hasAuthenticationResults() } returns hasAuthenticationResults
        return response
    }
}
