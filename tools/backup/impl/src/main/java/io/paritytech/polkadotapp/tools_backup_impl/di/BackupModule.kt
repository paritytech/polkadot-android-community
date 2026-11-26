package io.paritytech.polkadotapp.tools_backup_impl.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.tools_backup_api.domain.WalletPasskeysService
import io.paritytech.polkadotapp.tools_backup_impl.BuildConfig
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.PasskeyConfig
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.walletPasskeyConfig
import io.paritytech.polkadotapp.tools_backup_impl.domain.RealWalletPasskeysService

@Module
@InstallIn(SingletonComponent::class)
internal interface BackupModule {
    companion object {
        @Provides
        fun providePasskeyConfig(): PasskeyConfig {
            return walletPasskeyConfig(rpId = BuildConfig.PASSKEY_RP_ID)
        }
    }

    @Binds
    fun bindWalletPasskeysService(impl: RealWalletPasskeysService): WalletPasskeysService
}
