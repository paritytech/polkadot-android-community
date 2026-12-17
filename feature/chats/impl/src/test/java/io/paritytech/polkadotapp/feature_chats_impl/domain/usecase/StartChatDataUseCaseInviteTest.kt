package io.paritytech.polkadotapp.feature_chats_impl.domain.usecase

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.X25519PublicKey
import io.paritytech.polkadotapp.common.domain.model.intoAccountId
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_account_api.domain.model.MetaAccount
import io.paritytech.polkadotapp.feature_account_api.domain.model.SharedSecretDerivationDomain
import io.paritytech.polkadotapp.feature_chats_api.domain.error.StartChatError
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatId
import io.paritytech.polkadotapp.feature_chats_api.domain.model.Contact
import io.paritytech.polkadotapp.feature_chats_api.domain.model.OpenChatRequest
import io.paritytech.polkadotapp.feature_chats_api.presentation.model.toOpenChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.ContactsRepository
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatPeerContactData
import io.paritytech.polkadotapp.feature_chats_impl.presentation.search.models.toChatFeedPayload
import io.paritytech.polkadotapp.feature_usernames_api.domain.model.Username
import io.paritytech.polkadotapp.test_shared.any
import io.paritytech.polkadotapp.test_shared.whenever
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import kotlin.time.Instant

class StartChatDataUseCaseInviteTest {
    private val owner = ByteArray(32) { 1 }.intoAccountId()
    private val invitedPeer = ByteArray(32) { 2 }.intoAccountId()
    private val chatKey = X25519PublicKey.fromBytes(ByteArray(32) { 3 }.intoAccountId()).getOrThrow()
    private val username = Username.fromFullValue("friend.42")
    private val accounts = mock(AccountRepository::class.java)
    private val contacts = mock(ContactsRepository::class.java)
    private val directory = PeerDirectory()
    private val useCase = StartChatDataUseCase(directory, accounts, contacts)

    @Test
    fun `a known friend opens the existing chat without looking up the peer again`() = runBlocking<Unit> {
        withContact(contact(blocked = false))

        val request = useCase.forInvite(invitedPeer, owner).getOrThrow()!!.toChatFeedPayload().toOpenChatRequest()

        assertEquals(ChatId.fromContact(invitedPeer), (request as OpenChatRequest.ExistingChat).chatId)
        assertEquals(emptyList<AccountId>(), directory.lookups)
    }

    @Test
    fun `an unfamiliar friend opens an addressed composer without adding a contact`() = runBlocking<Unit> {
        withContact(null)
        withWalletAccount()
        directory.peer = ChatPeerContactData(invitedPeer, username, chatKey)

        val data = useCase.forInvite(invitedPeer, owner).getOrThrow()!!
        val request = data.toChatFeedPayload().toOpenChatRequest() as OpenChatRequest.StartChatWithContact

        assertEquals(invitedPeer, request.contactAccountId)
        assertEquals(username, request.username)
        assertArrayEquals(chatKey.bytes.value, request.chatKey)
        assertEquals(1L, request.ourMetaAccountId)
        assertEquals(SharedSecretDerivationDomain.CHAT, request.sharedSecretDerivationDomain)
        assertEquals(listOf(invitedPeer), directory.lookups)
        verifyNoContactAdded()
    }

    @Test
    fun `self and blocked contacts cannot open an invite chat`() = runBlocking<Unit> {
        withContact(contact(blocked = true))

        assertNull(useCase.forInvite(owner, owner).getOrThrow())
        assertNull(useCase.forInvite(invitedPeer, owner).getOrThrow())
        assertEquals(emptyList<AccountId>(), directory.lookups)
        verifyNoContactAdded()
    }

    @Test
    fun `an invite to an unavailable contact has no chat destination`() = runBlocking<Unit> {
        withContact(null)

        val result = useCase.forInvite(invitedPeer, owner)

        assertEquals(StartChatError.PeerNotRegistered, result.exceptionOrNull())
    }

    private suspend fun withContact(contact: Contact?) {
        whenever(contacts.getContact(invitedPeer)).thenReturn(contact)
    }

    private suspend fun withWalletAccount() {
        val account = mock(MetaAccount::class.java)
        whenever(account.id).thenReturn(1L)
        whenever(accounts.getWalletAccount()).thenReturn(account)
    }

    private suspend fun verifyNoContactAdded() {
        verify(contacts, never()).saveContact(any())
    }

    private fun contact(blocked: Boolean) = Contact(
        accountId = invitedPeer,
        username = username.getDisplayUsername(),
        chatKey = chatKey,
        ourMetaAccountId = 1L,
        avatarUrl = null,
        sharedSecretDerivationDomain = SharedSecretDerivationDomain.CHAT,
        isBlocked = blocked,
        addedAt = Instant.fromEpochSeconds(0),
    )

    private class PeerDirectory : GetChatPeerContactDataUseCase {
        var peer: ChatPeerContactData? = null
        val lookups = mutableListOf<AccountId>()

        override suspend fun getPeer(accountId: AccountId): Result<ChatPeerContactData?> {
            lookups.add(accountId)
            return Result.success(peer)
        }

        override suspend fun getPeers(accountIds: Collection<AccountId>): Result<Map<AccountId, ChatPeerContactData>> =
            error("Invite resolution expects one canonical peer")
    }
}
