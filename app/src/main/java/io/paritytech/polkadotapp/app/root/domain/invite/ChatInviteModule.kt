package io.paritytech.polkadotapp.app.root.domain.invite

import android.content.Context
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.app.BuildConfig
import io.paritytech.polkadotapp.common.utils.CoroutineDispatchers
import io.paritytech.polkadotapp.feature_chats_impl.domain.models.ChatInviteLink
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface DeferredChatInviteAvailability {
    @BindsOptionalOf
    fun deferredChatInvite(): DeferredChatInvite
}

@Module
@InstallIn(SingletonComponent::class)
internal object ChatInviteModule {
    @Provides
    fun provideLink(): ChatInviteLink = ChatInviteLink(BuildConfig.CHAT_INVITE_HOST)

    @Provides
    @Singleton
    fun provideInbox(@ApplicationContext context: Context, dispatchers: CoroutineDispatchers): ChatInviteInbox {
        val store = ChatInviteStore(File(context.noBackupFilesDir, "pending-chat-contact-link"))
        return ChatInviteInbox(store, dispatchers.io)
    }
}
