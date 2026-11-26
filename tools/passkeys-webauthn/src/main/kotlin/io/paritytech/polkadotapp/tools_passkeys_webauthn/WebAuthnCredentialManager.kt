package io.paritytech.polkadotapp.tools_passkeys_webauthn

import android.app.Activity
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PrepareGetCredentialResponse
import androidx.credentials.PublicKeyCredential
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_passkeys_webauthn.di.WebAuthn
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAuthenticationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequestOptions
import kotlinx.serialization.json.Json
import javax.inject.Inject

class WebAuthnCredentialManager @Inject constructor(
    private val credentialManager: CredentialManager,
    @WebAuthn private val json: Json,
) {
    suspend fun getPasskey(
        activity: Activity,
        options: WebAuthnRequestOptions,
    ): Result<WebAuthnAuthenticationResponse> {
        val request = passkeyRequest(options)

        return runCancellableCatching { credentialManager.getCredential(activity, request) }
            .flatMap { response -> decodeAuthentication(response.credential) }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    suspend fun preparePasskey(options: WebAuthnRequestOptions): Result<PrepareGetCredentialResponse> {
        val request = immediatePasskeyRequest(options)

        return runCancellableCatching { credentialManager.prepareGetCredential(request) }
    }

    internal fun decodeAuthentication(credential: Credential): Result<WebAuthnAuthenticationResponse> {
        if (credential !is PublicKeyCredential) return Result.failure(unexpectedCredential(credential))

        val responseJson = credential.authenticationResponseJson

        return json.decodeWebAuthnResponse(WebAuthnAuthenticationResponse.serializer(), responseJson)
    }

    private fun passkeyRequest(options: WebAuthnRequestOptions): GetCredentialRequest {
        return GetCredentialRequest(listOf(passkeyOption(options)))
    }

    private fun immediatePasskeyRequest(options: WebAuthnRequestOptions): GetCredentialRequest {
        return GetCredentialRequest.Builder()
            .addCredentialOption(passkeyOption(options))
            .setPreferImmediatelyAvailableCredentials(true)
            .build()
    }

    private fun passkeyOption(options: WebAuthnRequestOptions): GetPublicKeyCredentialOption {
        val requestJson = json.encodeToString(WebAuthnRequestOptions.serializer(), options)

        return GetPublicKeyCredentialOption(requestJson)
    }
}

private fun unexpectedCredential(credential: Credential): MalformedWebAuthnResponseException {
    val expectedType = PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL

    return MalformedWebAuthnResponseException("Expected a $expectedType credential, got ${credential.type}")
}
