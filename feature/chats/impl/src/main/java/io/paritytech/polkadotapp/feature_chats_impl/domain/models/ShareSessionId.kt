package io.paritytech.polkadotapp.feature_chats_impl.domain.models

import java.util.UUID

// Names the directory a single share is staged in, so each share can be discarded on its own.
@JvmInline
value class ShareSessionId(val value: String) {
    companion object {
        fun new(): ShareSessionId = ShareSessionId(UUID.randomUUID().toString())
    }
}
