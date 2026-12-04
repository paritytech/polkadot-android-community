package io.paritytech.polkadotapp.feature_chats_impl.domain.usecase

import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.feature_usernames_api.domain.model.Username
import io.paritytech.polkadotapp.feature_usernames_api.domain.usecase.ResolveUsernamesUseCase

// A failed lookup must not block the chat: the chat key comes from a separate read, and SyncContactUsernameUseCase fills a missing name later.
suspend fun ResolveUsernamesUseCase.resolvePeerUsernames(accountIds: Collection<AccountId>): Map<AccountId, Username?> {
    return invoke(accountIds)
        .logFailure("Failed to resolve peer usernames")
        .getOrDefault(emptyMap())
}

suspend fun ResolveUsernamesUseCase.resolvePeerUsername(accountId: AccountId): Username? {
    val usernames = resolvePeerUsernames(listOf(accountId))
    return usernames[accountId]
}
