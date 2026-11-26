package io.paritytech.polkadotapp.tools_passkeys_webauthn.model

import io.paritytech.polkadotapp.tools_passkeys_webauthn.createWebAuthnJson
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class WebAuthnOptionsEncodingTest {
    private val json = createWebAuthnJson()

    @Test
    fun `creation options encode every field with base64url bytes`() {
        val encoded = json.encodeToString(WebAuthnCreationOptions.serializer(), creationOptions())

        val expected = """
            {"rp":{"id":"wallet.example.org","name":"Wallet"},
            "user":{"id":"AQID","name":"Alice","displayName":"Alice"},
            "challenge":"-_8",
            "pubKeyCredParams":[{"type":"public-key","alg":-7}],
            "timeout":60000,
            "attestation":"none",
            "authenticatorSelection":{"residentKey":"required","userVerification":"preferred"},
            "extensions":{"prf":{"eval":{"first":"BAUG"}}}}
        """
        assertJsonEquals(expected, encoded)
    }

    @Test
    fun `request options leave absent credentials and extensions out`() {
        val options = requestOptions(allowCredentials = null, extensions = null)

        val encoded = json.encodeToString(WebAuthnRequestOptions.serializer(), options)

        val expected = """
            {"rpId":"wallet.example.org","challenge":"-_8","timeout":60000,"userVerification":"required"}
        """
        assertJsonEquals(expected, encoded)
    }

    @Test
    fun `request options carry the allowed credentials and the PRF salt`() {
        val allowed = listOf(WebAuthnCredentialDescriptor(WebAuthnCredentialType.PUBLIC_KEY, "Y3JlZA"))
        val options = requestOptions(allowed, prfExtension())

        val encoded = json.encodeToString(WebAuthnRequestOptions.serializer(), options)

        val expected = """
            {"rpId":"wallet.example.org","challenge":"-_8","timeout":60000,"userVerification":"required",
            "allowCredentials":[{"type":"public-key","id":"Y3JlZA"}],
            "extensions":{"prf":{"eval":{"first":"BAUG"}}}}
        """
        assertJsonEquals(expected, encoded)
    }

    private fun creationOptions(): WebAuthnCreationOptions = WebAuthnCreationOptions(
        rp = WebAuthnRelyingParty(id = "wallet.example.org", name = "Wallet"),
        user = WebAuthnUser(id = byteArrayOf(1, 2, 3), name = "Alice", displayName = "Alice"),
        challenge = CHALLENGE,
        pubKeyCredParams = listOf(WebAuthnCredentialParameters(WebAuthnCredentialType.PUBLIC_KEY, alg = -7)),
        timeout = 60_000L,
        attestation = WebAuthnAttestation.NONE,
        authenticatorSelection = WebAuthnAuthenticatorSelection(
            residentKey = WebAuthnRequirement.REQUIRED,
            userVerification = WebAuthnRequirement.PREFERRED,
        ),
        extensions = prfExtension(),
    )

    private fun requestOptions(
        allowCredentials: List<WebAuthnCredentialDescriptor>?,
        extensions: WebAuthnExtensionInputs?,
    ): WebAuthnRequestOptions = WebAuthnRequestOptions(
        rpId = "wallet.example.org",
        challenge = CHALLENGE,
        timeout = 60_000L,
        userVerification = WebAuthnRequirement.REQUIRED,
        allowCredentials = allowCredentials,
        extensions = extensions,
    )

    private fun prfExtension(): WebAuthnExtensionInputs {
        val salt = WebAuthnPrfValues(first = byteArrayOf(4, 5, 6))
        return WebAuthnExtensionInputs(WebAuthnPrfInputs(eval = salt))
    }

    private fun assertJsonEquals(expected: String, actual: String) {
        val expectedElement = Json.parseToJsonElement(expected)
        val actualElement = Json.parseToJsonElement(actual)

        assertEquals(expectedElement, actualElement)
    }

    private companion object {
        // 0xFB 0xFF encodes to "-_8" only in unpadded base64url, never in plain base64.
        val CHALLENGE = byteArrayOf(0xFB.toByte(), 0xFF.toByte())
    }
}
