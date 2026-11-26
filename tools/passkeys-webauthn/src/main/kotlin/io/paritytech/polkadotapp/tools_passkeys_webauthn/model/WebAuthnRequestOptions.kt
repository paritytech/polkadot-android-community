package io.paritytech.polkadotapp.tools_passkeys_webauthn.model

import kotlinx.serialization.Serializable

@Serializable
class WebAuthnRequestOptions(
    val rpId: String,
    val challenge: Base64UrlBytes,
    val timeout: Long,
    val userVerification: WebAuthnRequirement,
    val allowCredentials: List<WebAuthnCredentialDescriptor>?,
    val extensions: WebAuthnExtensionInputs?,
)

@Serializable
class WebAuthnCredentialDescriptor(val type: WebAuthnCredentialType, val id: String)
