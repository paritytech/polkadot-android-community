package io.paritytech.polkadotapp.tools_backup_impl.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.tools_backup_impl.data.passkey.createAttestationCbor
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.cbor.Cbor
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class AttestationCbor

@Module
@InstallIn(SingletonComponent::class)
internal object AttestationCborModule {
    @OptIn(ExperimentalSerializationApi::class)
    @Provides
    @Singleton
    @AttestationCbor
    fun provideAttestationCbor(): Cbor = createAttestationCbor()
}
