package io.paritytech.polkadotapp.feature_chats_impl.domain.mediaViewer

import android.net.Uri
import io.paritytech.polkadotapp.common.utils.FileSharing
import io.paritytech.polkadotapp.common.utils.coerceToUnit
import io.paritytech.polkadotapp.feature_chats_api.domain.model.OpenChatRequest
import io.paritytech.polkadotapp.feature_chats_impl.data.storage.MediaGalleryStorage
import io.paritytech.polkadotapp.feature_chats_impl.domain.originDisplay.MessageOriginDisplayResolver
import io.paritytech.polkadotapp.feature_chats_impl.domain.originDisplay.MessageOriginDisplayResolverProvider
import javax.inject.Inject

class ChatMediaViewerInteractor @Inject constructor(
    private val mediaGalleryStorage: MediaGalleryStorage,
    private val messageOriginDisplayResolverProvider: MessageOriginDisplayResolverProvider
) {
    suspend fun getMessageOriginDisplayResolver(request: OpenChatRequest): MessageOriginDisplayResolver {
        return messageOriginDisplayResolverProvider.getResolver(request)
    }

    suspend fun saveToGallery(media: Uri, isVideo: Boolean): Result<Unit> {
        return mediaGalleryStorage.saveToGallery(media, isVideo).coerceToUnit()
    }

    fun getShareableFile(media: Uri, isVideo: Boolean): FileSharing {
        return FileSharing(media, mediaGalleryStorage.mimeTypeOf(media, isVideo))
    }
}
