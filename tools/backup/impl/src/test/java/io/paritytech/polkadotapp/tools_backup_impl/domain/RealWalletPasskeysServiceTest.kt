package io.paritytech.polkadotapp.tools_backup_impl.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.paritytech.polkadotapp.common.data.time.TimeProvider
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyConfig
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyCredentials
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyOutput
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

private const val NOW = 1_795_694_400_000L

@OptIn(ExperimentalTime::class)
class RealWalletPasskeysServiceTest {
    private val passkeyId = PasskeyCredentialId("cGFzc2tleS1h")
    private val prfOutput = ByteArray(32) { it.toByte() }

    private val credentials = mockk<PasskeyCredentials>()
    private val timeProvider = mockk<TimeProvider> { every { now() } returns Instant.fromEpochMilliseconds(NOW) }

    @Test
    fun `wallet entropy is the first 16 bytes of the PRF output`() = runTest {
        withRegistration(prfOutput)

        val wallet = service().createWalletPasskey().getOrThrow()

        assertEquals(passkeyId, wallet.passkeyId)
        assertArrayEquals(prfOutput.copyOf(16), wallet.entropy)
    }

    @Test
    fun `the same PRF output restores the wallet it created`() = runTest {
        withRegistration(prfOutput)
        withAnyPasskeyAssertion(prfOutput.copyOf())

        val created = service().createWalletPasskey().getOrThrow()
        val restored = service().recoverWalletFromPasskey().getOrThrow()

        assertArrayEquals(created.entropy, restored.entropy)
    }

    @Test
    fun `a new passkey is dated now`() = runTest {
        withRegistration(prfOutput)

        service().createWalletPasskey()

        coVerify(exactly = 1) { credentials.register(Instant.fromEpochMilliseconds(NOW)) }
    }

    @Test
    fun `recovery lets the user pick any passkey`() = runTest {
        withAnyPasskeyAssertion(prfOutput)

        service().recoverWalletFromPasskey()

        coVerify(exactly = 1) { credentials.assertPasskey(null) }
    }

    @Test
    fun `deriving a wallet asks only for the given passkey`() = runTest {
        coEvery { credentials.assertPasskey(passkeyId) } returns Result.success(PasskeyOutput(passkeyId, prfOutput))

        val wallet = service().deriveWalletFromPasskey(passkeyId).getOrThrow()

        assertArrayEquals(prfOutput.copyOf(16), wallet.entropy)
    }

    @Test
    fun `passkeys are available with an RP ID`() {
        assertTrue(service(rpId = "wallet.example.org").isAvailable())
    }

    @Test
    fun `passkeys are unavailable without an RP ID`() {
        assertFalse(service(rpId = "").isAvailable())
    }

    @Test
    fun `the silent check is unavailable below Android 14 and asks no provider`() = runTest {
        val error = service().findPasskeySilently(passkeyId).exceptionOrNull()

        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
        coVerify(exactly = 0) { credentials.findPasskeyPresence(any()) }
    }

    private fun service(rpId: String = "wallet.example.org") = RealWalletPasskeysService(
        credentials = credentials,
        config = PasskeyConfig(rpId, prfSalt = ByteArray(32)),
        timeProvider = timeProvider,
    )

    private fun withRegistration(prfOutput: ByteArray) {
        coEvery { credentials.register(any()) } returns Result.success(PasskeyOutput(passkeyId, prfOutput))
    }

    private fun withAnyPasskeyAssertion(prfOutput: ByteArray) {
        coEvery { credentials.assertPasskey(null) } returns Result.success(PasskeyOutput(passkeyId, prfOutput))
    }
}
