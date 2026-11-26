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
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_webauthn.MalformedWebAuthnResponseException
import io.paritytech.polkadotapp.tools_passkeys_webauthn.WebAuthnCredentialManager
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequestOptions
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
private val CREATED_AT = Instant.fromEpochMilliseconds(1_795_694_400_000L)

@OptIn(ExperimentalTime::class)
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
        responses = PasskeyResponses(createAttestationCbor()),
    )

    @Test
    fun `registration returns the new passkey and its PRF output`() = runTest {
        withRegistrationResponse(prfOutput)

        val output = credentials.register(CREATED_AT).getOrThrow()

        assertEquals(passkeyId, output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    @Test
    fun `an assertion for one passkey asks Credential Manager for only that passkey`() = runTest {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput)
        coEvery { webAuthnCredentialManager.getPasskey(activity, any()) } returns Result.success(response)

        credentials.assertPasskey(passkeyId)

        verifyAssertionAllowsOnly(CREDENTIAL_ID)
    }

    @Test
    fun `an assertion response that cannot be read is unavailable`() = runTest {
        val malformed = MalformedWebAuthnResponseException("Expected a WebAuthn response, got none")
        coEvery { webAuthnCredentialManager.getPasskey(activity, any()) } returns Result.failure(malformed)

        val error = credentials.assertPasskey(allowed = null).exceptionOrNull()

        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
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
        val failures = listOf(
            GetCredentialUnknownException(),
            GetCredentialInterruptedException(),
            IllegalStateException(),
        )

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

    private fun prepareResponse(
        hasPasskeyResults: Boolean,
        hasAuthenticationResults: Boolean,
    ): PrepareGetCredentialResponse {
        val response = mockk<PrepareGetCredentialResponse>()
        val passkeyType = PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL
        every { response.hasCredentialResults(passkeyType) } returns hasPasskeyResults
        every { response.hasAuthenticationResults() } returns hasAuthenticationResults
        return response
    }

    private fun verifyAssertionAllowsOnly(id: String) {
        coVerify { webAuthnCredentialManager.getPasskey(activity, match { allowedIdsOf(it) == listOf(id) }) }
    }

    private fun allowedIdsOf(options: WebAuthnRequestOptions): List<String>? {
        return options.allowCredentials?.map { it.id }
    }
}
