package io.paritytech.polkadotapp.tools_passkeys_impl.data

import com.google.android.gms.fido.fido2.api.common.PublicKeyCredential
import com.google.android.gms.fido.fido2.api.common.PublicKeyCredentialCreationOptions
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_impl.data.model.PasskeyRegistrationResponse
import io.paritytech.polkadotapp.tools_passkeys_impl.di.PasskeyJson
import kotlinx.serialization.json.Json
import javax.inject.Inject

internal class PasskeyFido2Codec @Inject constructor(
    @PasskeyJson private val json: Json,
) {
    fun creationOptions(options: PasskeyCreationOptions): Result<PublicKeyCredentialCreationOptions> {
        val optionsJson = json.encodeToString(PasskeyCreationOptions.serializer(), options)

        return runCancellableCatching { PublicKeyCredentialCreationOptions(optionsJson) }
    }

    fun decodeRegistration(credential: PublicKeyCredential): Result<PasskeyRegistrationResponse> {
        return runCancellableCatching { credential.toJson() }.flatMap(::decodeRegistrationJson)
    }

    private fun decodeRegistrationJson(responseJson: String): Result<PasskeyRegistrationResponse> {
        return json.decodePasskeyResponse(PasskeyRegistrationResponse.serializer(), responseJson)
    }
}
