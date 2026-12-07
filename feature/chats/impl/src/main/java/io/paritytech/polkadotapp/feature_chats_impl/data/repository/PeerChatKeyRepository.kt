package io.paritytech.polkadotapp.feature_chats_impl.data.repository

import io.novasama.substrate_sdk_android.extensions.toHexString
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.X25519PublicKey
import io.paritytech.polkadotapp.common.domain.model.x25519OrNull
import io.paritytech.polkadotapp.common.utils.mapValuesNotNull
import io.paritytech.polkadotapp.feature_dotns_gateway_api.data.repository.DotNsGatewayRepository
import javax.inject.Inject

interface PeerChatKeyRepository {
    suspend fun getChatKeys(accountIds: Collection<AccountId>): Result<Map<AccountId, X25519PublicKey>>
}

suspend fun PeerChatKeyRepository.getChatKey(accountId: AccountId): Result<X25519PublicKey?> {
    return getChatKeys(listOf(accountId)).map { chatKeys -> chatKeys[accountId] }
}

suspend fun PeerChatKeyRepository.requireChatKey(accountId: AccountId): Result<X25519PublicKey> {
    return getChatKey(accountId).mapCatching { chatKey ->
        chatKey ?: error("Expected an X25519 lite chat key in DotNsGateway.AccountNames for 0x${accountId.value.toHexString()}, found none")
    }
}

class RealPeerChatKeyRepository @Inject constructor(
    private val dotNsGatewayRepository: DotNsGatewayRepository,
) : PeerChatKeyRepository {
    override suspend fun getChatKeys(accountIds: Collection<AccountId>): Result<Map<AccountId, X25519PublicKey>> {
        return dotNsGatewayRepository.getAccountNames(accountIds).map { namesByAccount ->
            namesByAccount.mapValuesNotNull { (_, names) -> names.liteChatKey?.x25519OrNull() }
        }
    }
}
