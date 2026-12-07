package io.paritytech.polkadotapp.feature_chats_impl.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import io.paritytech.polkadotapp.common.domain.model.AccountEcdhKey
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.X25519PublicKey
import io.paritytech.polkadotapp.common.domain.model.toDataByteArray
import io.paritytech.polkadotapp.feature_dotns_gateway_api.data.repository.DotNsGatewayRepository
import io.paritytech.polkadotapp.feature_dotns_gateway_api.domain.model.DotNsAccountNames
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RealPeerChatKeyRepositoryTest {
    private val dotNsGatewayRepository = mockk<DotNsGatewayRepository>()
    private val repository = RealPeerChatKeyRepository(dotNsGatewayRepository)

    @Test
    fun `returns the X25519 lite chat key of each account`() = runTest {
        stubNames(mapOf(ALICE to names(AccountEcdhKey.X25519(ALICE_KEY))))

        val chatKeys = repository.getChatKeys(listOf(ALICE)).getOrThrow()

        assertEquals(mapOf(ALICE to ALICE_KEY), chatKeys)
    }

    @Test
    fun `skips accounts with no lite chat key or an unsupported key type`() = runTest {
        val unknownKey = AccountEcdhKey.Unknown(ByteArray(65) { 4 }.toDataByteArray())
        stubNames(mapOf(ALICE to names(null), BOB to names(unknownKey)))

        val chatKeys = repository.getChatKeys(listOf(ALICE, BOB)).getOrThrow()

        assertTrue(chatKeys.isEmpty())
    }

    @Test
    fun `requireChatKey fails when the account has no DotNS record`() = runTest {
        stubNames(emptyMap())

        val result = repository.requireChatKey(ALICE)

        assertTrue(result.isFailure)
    }

    private fun stubNames(namesByAccount: Map<AccountId, DotNsAccountNames>) {
        coEvery { dotNsGatewayRepository.getAccountNames(any()) } returns Result.success(namesByAccount)
    }

    private fun names(liteChatKey: AccountEcdhKey?): DotNsAccountNames {
        return DotNsAccountNames(liteLabel = "alice.42", fullLabel = null, liteChatKey = liteChatKey)
    }

    private companion object {
        val ALICE = ByteArray(32) { 1 }.toDataByteArray()
        val BOB = ByteArray(32) { 2 }.toDataByteArray()
        val ALICE_KEY = X25519PublicKey.fromBytes(ByteArray(32) { 3 }.toDataByteArray()).getOrThrow()
    }
}
