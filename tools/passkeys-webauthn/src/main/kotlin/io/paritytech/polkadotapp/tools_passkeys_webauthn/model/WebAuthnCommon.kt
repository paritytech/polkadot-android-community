package io.paritytech.polkadotapp.tools_passkeys_webauthn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class WebAuthnCredentialType {
    @SerialName("public-key")
    PUBLIC_KEY,
}

@Serializable
enum class WebAuthnRequirement {
    @SerialName("required")
    REQUIRED,

    @SerialName("preferred")
    PREFERRED,

    @SerialName("discouraged")
    DISCOURAGED,
}

@Serializable
class WebAuthnExtensionInputs(val prf: WebAuthnPrfInputs)

@Serializable
class WebAuthnPrfInputs(val eval: WebAuthnPrfValues)

@Serializable
class WebAuthnPrfValues(val first: Base64UrlBytes)
