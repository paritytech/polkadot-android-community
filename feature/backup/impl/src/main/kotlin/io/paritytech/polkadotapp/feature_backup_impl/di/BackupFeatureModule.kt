package io.paritytech.polkadotapp.feature_backup_impl.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.paritytech.polkadotapp.common.presentation.AppInitializer
import io.paritytech.polkadotapp.common.presentation.tabs.TabWarningProvider
import io.paritytech.polkadotapp.feature_backup_api.domain.WalletBackupStatusService
import io.paritytech.polkadotapp.feature_backup_api.domain.usecase.ImportAccountFromBackupUseCase
import io.paritytech.polkadotapp.feature_backup_impl.ManualMnemonicInteractor
import io.paritytech.polkadotapp.feature_backup_impl.RealManualMnemonicInteractor
import io.paritytech.polkadotapp.feature_backup_impl.data.createWalletBackupJson
import io.paritytech.polkadotapp.feature_backup_impl.domain.BackupTabWarningProvider
import io.paritytech.polkadotapp.feature_backup_impl.domain.PasskeyPresenceCheck
import io.paritytech.polkadotapp.feature_backup_impl.domain.RealWalletBackupStatusService
import io.paritytech.polkadotapp.feature_backup_impl.domain.usecase.RealImportAccountFromBackupUseCase
import kotlinx.serialization.json.Json
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class WalletBackupJson

@Module
@InstallIn(SingletonComponent::class)
interface BackupFeatureModule {
    companion object {
        @Provides
        @Singleton
        @WalletBackupJson
        fun provideWalletBackupJson(): Json = createWalletBackupJson()
    }

    @Binds
    fun bindManualMnemonicInteractor(impl: RealManualMnemonicInteractor): ManualMnemonicInteractor

    @Binds
    fun bindImportAccountFromBackupUseCase(impl: RealImportAccountFromBackupUseCase): ImportAccountFromBackupUseCase

    @Binds
    @IntoSet
    fun bindBackupTabWarningProvider(impl: BackupTabWarningProvider): TabWarningProvider

    @Binds
    fun bindWalletBackupStatusService(impl: RealWalletBackupStatusService): WalletBackupStatusService

    @Binds
    @IntoSet
    fun bindPasskeyPresenceCheck(impl: PasskeyPresenceCheck): AppInitializer
}
