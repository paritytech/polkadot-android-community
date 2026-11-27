package io.paritytech.polkadotapp.tools_passkeys_impl.domain

import androidx.activity.ComponentActivity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.tools_passkeys_api.domain.PasskeyId
import io.paritytech.polkadotapp.tools_passkeys_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_impl.CREDENTIAL_ID
import io.paritytech.polkadotapp.tools_passkeys_impl.GPM_AAGUID
import io.paritytech.polkadotapp.tools_passkeys_impl.authenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.authenticatorDataResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.data.Fido2RegistrationCancelledException
import io.paritytech.polkadotapp.tools_passkeys_impl.data.PasskeyAttestationReader
import io.paritytech.polkadotapp.tools_passkeys_impl.data.PasskeyCredentialManager
import io.paritytech.polkadotapp.tools_passkeys_impl.data.PasskeyFido2Registration
import io.paritytech.polkadotapp.tools_passkeys_impl.data.createAttestationCbor
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRequestOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.hexBytes
import io.paritytech.polkadotapp.tools_passkeys_impl.registrationResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

private const val RP_ID = "wallet.example.org"
private const val PASSKEY_NAME = "Polkadot App wallet · 26 Nov 2026"
private val PRF_SALT = ByteArray(32) { 7 }

class RealPasskeysServiceTest {
    private val passkeyId = PasskeyId(CREDENTIAL_ID)
    private val prfOutput = ByteArray(32) { 9 }

    private val activity = mockk<ComponentActivity>()
    private val contextManager = mockk<ContextManager> {
        every { requireActivity() } returns activity
    }
    private val fido2Registration = mockk<PasskeyFido2Registration>()
    private val credentialManager = mockk<PasskeyCredentialManager>()

    @Test
    fun `registration returns the new passkey and its PRF output`() = runTest {
        withRegistration(GPM_AAGUID)

        val passkey = service().registerPrfPasskey(PASSKEY_NAME, PRF_SALT).getOrThrow()

        assertEquals(passkeyId, passkey.id)
        assertArrayEquals(prfOutput, passkey.prfOutput)
    }

    @Test
    fun `registration names the passkey and evaluates the salt for the configured RP ID`() = runTest {
        withRegistration(GPM_AAGUID)

        service().registerPrfPasskey(PASSKEY_NAME, PRF_SALT)

        coVerify { fido2Registration.register(activity, match(::isWalletRegistration)) }
    }

    @Test
    fun `registration by another passkey provider is unavailable`() = runTest {
        withRegistration(hexBytes("d548826e79b4db40a3d811116f7e8349"))

        val error = service().registerPrfPasskey(PASSKEY_NAME, PRF_SALT).exceptionOrNull()

        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
    }

    @Test
    fun `a registration that returned no credential is a cancellation`() = runTest {
        val cancelled = Fido2RegistrationCancelledException()
        coEvery { fido2Registration.register(activity, any()) } returns Result.failure(cancelled)

        val error = service().registerPrfPasskey(PASSKEY_NAME, PRF_SALT).exceptionOrNull()

        assertSame(PasskeyError.Cancelled, error)
    }

    @Test
    fun `without a foreground activity the passkey sheet is a transient failure`() = runTest {
        every { contextManager.requireActivity() } throws IllegalArgumentException("Required value was null.")

        val error = service().getPrfPasskey(allowedId = null, PRF_SALT).exceptionOrNull()

        assertTrue("Expected PasskeyError.Transient, got $error", error is PasskeyError.Transient)
    }

    @Test
    fun `an assertion for one passkey asks Credential Manager for only that passkey`() = runTest {
        withAssertion()

        val passkey = service().getPrfPasskey(passkeyId, PRF_SALT).getOrThrow()

        assertArrayEquals(prfOutput, passkey.prfOutput)
        coVerify { credentialManager.getPasskey(activity, match { allowedIdsOf(it) == listOf(CREDENTIAL_ID) }) }
    }

    @Test
    fun `an assertion evaluates the salt for the configured RP ID`() = runTest {
        withAssertion()

        service().getPrfPasskey(allowedId = null, PRF_SALT)

        coVerify { credentialManager.getPasskey(activity, match(::isWalletAssertion)) }
    }

    @Test
    fun `passkeys are available with an RP ID`() {
        assertTrue(service(rpId = RP_ID).isAvailable())
    }

    @Test
    fun `passkeys are unavailable without an RP ID`() {
        assertFalse(service(rpId = "").isAvailable())
    }

    @Test
    fun `the silent check is unavailable below Android 14 and asks no provider`() = runTest {
        val error = service().checkPrfPasskeyExists(passkeyId).exceptionOrNull()

        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
        coVerify(exactly = 0) { credentialManager.preparePasskey(any()) }
    }

    private fun service(rpId: String = RP_ID) = RealPasskeysService(
        config = PasskeysConfig(rpId),
        contextManager = contextManager,
        fido2Registration = fido2Registration,
        credentialManager = credentialManager,
        attestationReader = PasskeyAttestationReader(createAttestationCbor()),
    )

    private fun withRegistration(aaguid: ByteArray) {
        val response = registrationResponse(authenticatorDataResponse(aaguid), prfOutput)
        coEvery { fido2Registration.register(activity, any()) } returns Result.success(response)
    }

    private fun withAssertion() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput)
        coEvery { credentialManager.getPasskey(activity, any()) } returns Result.success(response)
    }

    private fun isWalletRegistration(options: PasskeyCreationOptions): Boolean {
        val evaluatedSalt = options.extensions.prf.eval.first

        return options.rp.id == RP_ID && options.user.name == PASSKEY_NAME && evaluatedSalt.contentEquals(PRF_SALT)
    }

    private fun isWalletAssertion(options: PasskeyRequestOptions): Boolean {
        val evaluatedSalt = options.extensions?.prf?.eval?.first

        return options.rpId == RP_ID && evaluatedSalt.contentEquals(PRF_SALT)
    }

    private fun allowedIdsOf(options: PasskeyRequestOptions): List<String>? {
        return options.allowCredentials?.map { it.id }
    }
}
