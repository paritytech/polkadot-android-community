package io.paritytech.polkadotapp.feature_chats_impl.domain.usecase

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.X25519PublicKey
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_account_api.data.repository.AccountRepository
import io.paritytech.polkadotapp.feature_account_api.domain.model.SharedSecretDerivationDomain
import io.paritytech.polkadotapp.feature_chats_api.domain.error.StartChatError
import io.paritytech.polkadotapp.feature_chats_api.domain.error.asStartChatError
import io.paritytech.polkadotapp.feature_chats_api.domain.model.ContactOrigins
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.ContactsRepository
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.PeerChatKeyRepository
import io.paritytech.polkadotapp.feature_chats_impl.data.repository.getChatKey
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.StartChatData
import io.paritytech.polkadotapp.feature_usernames_api.domain.usecase.ResolveUsernamesUseCase
import javax.inject.Inject

class StartChatDataUseCase @Inject constructor(
    private val peerChatKeyRepository: PeerChatKeyRepository,
    private val resolveUsernamesUseCase: ResolveUsernamesUseCase,
    private val accountRepository: AccountRepository,
    private val contactsRepository: ContactsRepository
) {
    suspend operator fun invoke(contactAccountId: AccountId): Result<StartChatData> {
        val existingContact = contactsRepository.getContact(contactAccountId)
        if (existingContact != null) {
            return Result.success(StartChatData.ExistingChat(contactAccountId))
        }

        return peerChatKeyRepository.getChatKey(contactAccountId)
            .mapError(Throwable::asStartChatError)
            .flatMap { chatKey ->
                if (chatKey == null) {
                    Result.failure(StartChatError.PeerNotRegistered)
                } else {
                    runCancellableCatching { newChat(contactAccountId, chatKey) }
                        .mapError(Throwable::asStartChatError)
                }
            }
    }

    private suspend fun newChat(contactAccountId: AccountId, chatKey: X25519PublicKey): StartChatData {
        val walletAccount = accountRepository.getWalletAccount()
        val username = resolveUsernamesUseCase.resolvePeerUsername(contactAccountId)

        return StartChatData.NewChat(
            contactAccountId = contactAccountId,
            username = username,
            avatar = null,
            chatKey = chatKey,
            sharedSecretDerivationDomain = SharedSecretDerivationDomain.CHAT,
            ourMetaAccountId = walletAccount.id,
            origin = ContactOrigins.CONTACT_CHAT
        )
    }
}
