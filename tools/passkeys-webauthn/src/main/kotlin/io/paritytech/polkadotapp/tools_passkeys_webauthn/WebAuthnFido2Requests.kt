package io.paritytech.polkadotapp.tools_passkeys_webauthn

import com.google.android.gms.fido.fido2.api.common.PublicKeyCredential
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredentialCreationOptions
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_passkeys_webauthn.di.WebAuthn
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRegistrationResponse
import kotlinx.serialization.json.Json
import javax.inject.Inject

class WebAuthnFido2Requests @Inject constructor(
    @WebAuthn private val json: Json,
) {
    fun creationOptions(options: WebAuthnCreationOptions): Result<PublicKeyCredentialCreationOptions> {
        val optionsJson = json.encodeToString(WebAuthnCreationOptions.serializer(), options)

        return runCancellableCatching { PublicKeyCredentialCreationOptions(optionsJson) }
    }

    fun decodeRegistration(credential: PublicKeyCredential): Result<WebAuthnRegistrationResponse> {
        return runCancellableCatching { credential.toJson() }.flatMap(::decodeRegistrationJson)
    }

    private fun decodeRegistrationJson(responseJson: String): Result<WebAuthnRegistrationResponse> {
        return json.decodeWebAuthnResponse(WebAuthnRegistrationResponse.serializer(), responseJson)
    }
}
