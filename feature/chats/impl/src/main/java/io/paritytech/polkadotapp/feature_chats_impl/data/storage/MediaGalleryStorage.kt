package io.paritytech.polkadotapp.feature_chats_impl.data.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.common.utils.flatMap
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import javax.inject.Inject

class MediaGalleryStorage @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val coroutineDispatchers: CoroutineDispatchers
) {
    private val contentResolver = context.contentResolver

    // Attachments are stored under generated names, so the resolver may only report application/octet-stream.
    fun mimeTypeOf(uri: Uri, isVideo: Boolean): String {
        return contentResolver.getType(uri)
            ?.takeIf { it.startsWith(MIME_IMAGE_PREFIX) || it.startsWith(MIME_VIDEO_PREFIX) }
            ?: if (isVideo) FALLBACK_VIDEO_MIME_TYPE else FALLBACK_IMAGE_MIME_TYPE
    }

    suspend fun saveToGallery(source: Uri, isVideo: Boolean): Result<Uri> = withContext(coroutineDispatchers.io) {
        createPendingEntry(source, isVideo).flatMap { target -> copyInto(source, target) }
    }

    private fun createPendingEntry(source: Uri, isVideo: Boolean): Result<Uri> {
        val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val directory = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.lastPathSegment ?: "${System.currentTimeMillis()}")
            put(MediaStore.MediaColumns.MIME_TYPE, mimeTypeOf(source, isVideo))
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$directory/${albumName()}")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        return contentResolver.insert(collection, values)
            ?.let { Result.success(it) }
            ?: Result.failure(IllegalStateException("MediaStore refused the insert"))
    }

    private fun copyInto(source: Uri, target: Uri): Result<Uri> {
        return runCatching {
            contentResolver.openInputStream(source)?.use { input ->
                contentResolver.openOutputStream(target)?.use { output ->
                    input.copyTo(output)
                } ?: throw FileNotFoundException("Cannot open file: $target")
            } ?: throw FileNotFoundException("Cannot open file: $source")

            contentResolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            target
        }.onFailure {
            runCatching { contentResolver.delete(target, null, null) }
        }
    }

    private fun albumName(): String {
        return context.applicationInfo.loadLabel(context.packageManager).toString()
    }

    companion object {
        private const val MIME_IMAGE_PREFIX = "image/"
        private const val MIME_VIDEO_PREFIX = "video/"
        private const val FALLBACK_IMAGE_MIME_TYPE = "image/jpeg"
        private const val FALLBACK_VIDEO_MIME_TYPE = "video/mp4"
    }
}
