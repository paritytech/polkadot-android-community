package io.paritytech.polkadotapp.tools_passkeys_webauthn.di

import androidx.credentials.CredentialManager
import com.google.android.gms.fido.Fido
import com.google.android.gms.fido.fido2.Fido2ApiClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.common.presentation.resources.ContextManager
import io.paritytech.polkadotapp.tools_passkeys_webauthn.createWebAuthnJson
import kotlinx.serialization.json.Json
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class WebAuthn

@Module
@InstallIn(SingletonComponent::class)
internal object WebAuthnModule {
    @Provides
    @Singleton
    @WebAuthn
    fun provideWebAuthnJson(): Json = createWebAuthnJson()

    @Provides
    @Singleton
    fun provideCredentialManager(contextManager: ContextManager): CredentialManager {
        return CredentialManager.create(contextManager.applicationContext)
    }

    @Provides
    @Singleton
    fun provideFido2ApiClient(contextManager: ContextManager): Fido2ApiClient {
        return Fido.getFido2ApiClient(contextManager.applicationContext)
    }
}
