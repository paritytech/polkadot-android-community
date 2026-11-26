package io.paritytech.polkadotapp.tools_passkeys_webauthn.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
class WebAuthnCreationOptions(
    val rp: WebAuthnRelyingParty,
    val user: WebAuthnUser,
    val challenge: Base64UrlBytes,
    val pubKeyCredParams: List<WebAuthnCredentialParameters>,
    val timeout: Long,
    val attestation: WebAuthnAttestation,
    val authenticatorSelection: WebAuthnAuthenticatorSelection,
    val extensions: WebAuthnExtensionInputs,
)

@Serializable
class WebAuthnRelyingParty(val id: String, val name: String)

@Serializable
class WebAuthnUser(val id: Base64UrlBytes, val name: String, val displayName: String)

@Serializable
class WebAuthnCredentialParameters(val type: WebAuthnCredentialType, val alg: Int)

@Serializable
class WebAuthnAuthenticatorSelection(
    val residentKey: WebAuthnRequirement,
    val userVerification: WebAuthnRequirement,
)

@Serializable
enum class WebAuthnAttestation {
    @SerialName("none")
    NONE,

    @SerialName("indirect")
    INDIRECT,

    @SerialName("direct")
    DIRECT,

    @SerialName("enterprise")
    ENTERPRISE,
}
