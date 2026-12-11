package io.paritytech.polkadotapp.feature_device_sync_debug_ui.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.paritytech.polkadotapp.common.presentation.AppInitializer
import io.paritytech.polkadotapp.feature_device_sync_debug_ui.DeviceTransferDebugButtonInstaller

@Module
@InstallIn(SingletonComponent::class)
interface DeviceTransferDebugModule {
    @Binds
    @IntoSet
    fun bindDebugButtonInstaller(impl: DeviceTransferDebugButtonInstaller): AppInitializer
}
