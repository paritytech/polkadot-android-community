package io.paritytech.polkadotapp.tools_passkeys_webauthn.model

import kotlinx.serialization.Serializable

@Serializable
class WebAuthnRegistrationResponse(
    val id: String,
    val response: WebAuthnAttestationResponse,
    val clientExtensionResults: WebAuthnExtensionOutputs,
)

@Serializable
class WebAuthnAttestationResponse(
    val authenticatorData: Base64UrlBytes?,
    val attestationObject: Base64UrlBytes?,
)

@Serializable
class WebAuthnAuthenticationResponse(
    val id: String,
    val clientExtensionResults: WebAuthnExtensionOutputs,
)

@Serializable
class WebAuthnExtensionOutputs(val prf: WebAuthnPrfOutputs?)

@Serializable
class WebAuthnPrfOutputs(val results: WebAuthnPrfValues?)
