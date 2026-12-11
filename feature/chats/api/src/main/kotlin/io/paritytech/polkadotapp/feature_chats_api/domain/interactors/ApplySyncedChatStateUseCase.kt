package io.paritytech.polkadotapp.feature_chats_api.domain.interactors

import io.paritytech.polkadotapp.feature_chats_api.domain.model.ChatStateForSync
import io.paritytech.polkadotapp.feature_chats_api.domain.model.SyncedMessagePlacement

interface ApplySyncedChatStateUseCase {
    suspend fun applyBlockStates(states: List<ChatStateForSync.BlockState>)

    suspend fun applyIncomingRequests(requests: List<ChatStateForSync.IncomingRequest>, placement: SyncedMessagePlacement)

    suspend fun applyIncomingRequestUpdates(updates: List<ChatStateForSync.IncomingRequestUpdate>)

    suspend fun applyOutgoingRequests(requests: List<ChatStateForSync.OutgoingRequest>, placement: SyncedMessagePlacement): Result<Unit>

    suspend fun applyOutgoingRequestUpdates(updates: List<ChatStateForSync.OutgoingRequestUpdate>, removedAt: Long)

    suspend fun applyContactDevices(changes: List<ChatStateForSync.ContactDeviceChange>)
}
