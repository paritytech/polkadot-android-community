package io.paritytech.polkadotapp.feature_chats_impl.domain.usecase

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.requireNotNull
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_account_api.domain.model.SharedSecretDerivationDomain
import io.paritytech.polkadotapp.feature_chats_api.domain.error.StartChatError
import io.paritytech.polkadotapp.feature_chats_api.domain.error.asStartChatError
import io.paritytech.polkadotapp.feature_chats_api.domain.model.Contact
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ContactOrigins
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.ContactsRepository
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatPeerContactData
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.StartChatData
import javax.inject.Inject

class StartChatDataUseCase @Inject constructor(
    private val getChatPeerContactDataUseCase: GetChatPeerContactDataUseCase,
    private val accountRepository: AccountRepository,
    private val contactsRepository: ContactsRepository
) {
    suspend operator fun invoke(contactAccountId: AccountId): Result<StartChatData> =
        resolve(contactAccountId, contactsRepository.getContact(contactAccountId))

    suspend fun forInvite(contactAccountId: AccountId, ourAccountId: AccountId): Result<StartChatData?> {
        if (contactAccountId == ourAccountId) return Result.success(null)
        return runCancellableCatching { contactsRepository.getContact(contactAccountId) }.flatMap { contact ->
            if (contact?.isBlocked == true) Result.success(null) else resolve(contactAccountId, contact)
        }
    }

    private suspend fun resolve(contactAccountId: AccountId, existingContact: Contact?): Result<StartChatData> {
        if (existingContact != null) {
            return Result.success(StartChatData.ExistingChat(contactAccountId))
        }

        return getChatPeerContactDataUseCase.getPeer(contactAccountId)
            .mapError(Throwable::asStartChatError)
            .requireNotNull { StartChatError.PeerNotRegistered }
            .flatMap { peer ->
                runCancellableCatching { newChat(peer) }
                    .mapError(Throwable::asStartChatError)
            }
    }

    private suspend fun newChat(peer: ChatPeerContactData): StartChatData {
        val walletAccount = accountRepository.getWalletAccount()

        return StartChatData.NewChat(
            contactAccountId = peer.accountId,
            username = peer.username,
            avatar = null,
            chatKey = peer.chatKey,
            sharedSecretDerivationDomain = SharedSecretDerivationDomain.CHAT,
            ourMetaAccountId = walletAccount.id,
            origin = ContactOrigins.CONTACT_CHAT
        )
    }
}
