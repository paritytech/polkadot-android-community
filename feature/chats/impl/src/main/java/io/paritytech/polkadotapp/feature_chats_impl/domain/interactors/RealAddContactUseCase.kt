package io.paritytech.polkadotapp.feature_chats_impl.domain.interactors

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.CurrentTimeContext
import io.paritytech.polkadotapp.common.domain.model.X25519PublicKey
import io.paritytech.polkadotapp.common.domain.model.requireX25519PublicKey
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapToSet
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_account_api.domain.model.SharedSecretDerivationDomain
import io.paritytech.polkadotapp.feature_chats_api.domain.interactors.AddContactUseCase
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatId
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatMessage
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatMessageOrigin
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatRequest
import io.paritytech.polkadotapp.feature_chats_api.domain.model.Contact
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ContactOrigin
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ContactOrigins
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.ChatRequestRepository
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.ChatRoomRepository
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.ContactsRepository
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.PeerChatKeyRepository
import io.paritytech.polkadotapp.feature_chats_impl.domain.ChatEngine
import io.paritytech.polkadotapp.feature_chats_impl.domain.chatRequest.newOutgoingChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.domain.usecase.resolvePeerUsernames
import io.paritytech.polkadotapp.feature_usernames_api.domain.model.Username
import io.paritytech.polkadotapp.feature_usernames_api.domain.usecase.ResolveUsernamesUseCase
import io.paritytech.polkadotapp.tools_push_notifications_api.PushNotificationsHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import kotlin.time.Instant

class RealAddContactUseCase @Inject constructor(
    private val contactsRepository: ContactsRepository,
    private val chatRequestRepository: ChatRequestRepository,
    private val chatRoomRepository: ChatRoomRepository,
    private val pushNotificationsHelper: PushNotificationsHelper,
    private val chatEngine: ChatEngine,
    private val coroutineDispatchers: CoroutineDispatchers,
    private val peerChatKeyRepository: PeerChatKeyRepository,
    private val resolveUsernamesUseCase: ResolveUsernamesUseCase,
    private val accountRepository: AccountRepository,
    private val currentTimeContext: CurrentTimeContext,
) : AddContactUseCase {
    override suspend fun addContactWithChatRequest(
        contactAccountId: AccountId,
        username: Username?,
        avatar: String?,
        chatKey: ByteArray,
        sharedSecretDerivationDomain: SharedSecretDerivationDomain,
        ourMetaAccountId: Long,
        origin: ContactOrigin,
        welcomeMessage: ChatMessage.Content.RichText?,
    ): Result<Unit> = withContext(coroutineDispatchers.io) {
        val token = pushNotificationsHelper.getCurrentToken()

        val contact = Contact(
            accountId = contactAccountId,
            username = username?.getDisplayUsername(),
            chatKey = chatKey.requireX25519PublicKey(),
            sharedSecretDerivationDomain = sharedSecretDerivationDomain,
            ourMetaAccountId = ourMetaAccountId,
            avatarUrl = avatar,
            origin = origin,
            lastSharedPushToken = token,
            addedAt = currentTimeContext.currentTime(),
        )

        Timber.i("addContact: recording chat request to ${contact.accountId} for background delivery")
        createPendingContactChat(contact, newOutgoingChatRequest(), welcomeMessage)
    }

    override suspend fun addAlreadyEstablishedContactsById(accountIds: List<AccountId>): Result<Unit> {
        if (accountIds.isEmpty()) return Result.success(Unit)

        return peerChatKeyRepository.getChatKeys(accountIds).flatMap { chatKeyByAccount ->
            val usernameByAccount = resolveUsernamesUseCase.resolvePeerUsernames(accountIds)

            runCatching {
                val walletAccount = accountRepository.getWalletAccount()
                val now = currentTimeContext.currentTime()

                accountIds.forEach { accountId ->
                    val chatKey = chatKeyByAccount[accountId] ?: run {
                        Timber.w("addAlreadyEstablishedContactsById: no chat key for 0x%s", accountId.value.toHexString())
                        return@forEach
                    }
                    runCatching {
                        val username = usernameByAccount[accountId]
                        val contact = alreadyEstablishedContact(accountId, chatKey, username, walletAccount.id, now)
                        contactsRepository.saveContact(contact)
                        chatRoomRepository.createRoomIfNotExists(ChatId.fromContact(contact.accountId))
                    }.onFailure {
                        Timber.w(it, "addAlreadyEstablishedContactsById: save failed for 0x${accountId.value.toHexString()}")
                    }
                }
            }
        }
    }

    override suspend fun getContactsAddedAfter(after: Instant): List<Contact> {
        return contactsRepository.getAddedAfter(after)
    }

    override suspend fun getEstablishedContactsAddedAfter(after: Instant): List<Contact> {
        return contactsRepository.getEstablishedAfter(after)
    }

    override fun subscribeContactAccountIds(): Flow<Set<AccountId>> {
        return contactsRepository.subscribeContacts()
            .map { contacts -> contacts.mapToSet { it.accountId } }
    }

    override fun observeContactsChanged(): Flow<Unit> = contactsRepository.observeContactsChanged()

    private fun alreadyEstablishedContact(
        accountId: AccountId,
        chatKey: X25519PublicKey,
        username: Username?,
        ourMetaAccountId: Long,
        addedAt: Instant
    ): Contact {
        return Contact(
            accountId = accountId,
            username = username?.getDisplayUsername(),
            chatKey = chatKey,
            ourMetaAccountId = ourMetaAccountId,
            avatarUrl = null,
            sharedSecretDerivationDomain = SharedSecretDerivationDomain.CHAT,
            origin = ContactOrigins.CONTACT_CHAT,
            addedAt = addedAt,
            establishedAt = addedAt,
        )
    }

    // The contact link is written last: it is what makes a recorded request visible to background delivery,
    // which reads the welcome message back and sends the request from an unlinkable account.
    private suspend fun createPendingContactChat(
        contact: Contact,
        chatRequest: ChatRequest,
        welcomeMessage: ChatMessage.Content.RichText?,
    ): Result<Unit> = runCancellableCatching {
        contactsRepository.withTransaction {
            chatRequestRepository.save(chatRequest)
            chatRoomRepository.createRoomIfNotExists(ChatId.fromContact(contact.accountId))
            welcomeMessage?.let { saveWelcomeMessage(contact, chatRequest, it) }
            contactsRepository.saveContact(contact.copy(pendingChatRequestId = chatRequest.id))
        }
    }

    private suspend fun saveWelcomeMessage(
        contact: Contact,
        chatRequest: ChatRequest,
        welcomeMessage: ChatMessage.Content.RichText?,
    ) {
        val chatMessage = ChatMessage(
            id = chatRequest.id,
            chatId = ChatId.fromContact(contact.accountId),
            timestamp = chatRequest.timestamp,
            content = ChatMessage.Content.ChatRequest(welcomeMessage),
            origin = ChatMessageOrigin.User,
            status = ChatMessage.Status.PROCESSING,
            sortOrder = null,
        )

        chatEngine.saveMessage(chatMessage)
    }
}
