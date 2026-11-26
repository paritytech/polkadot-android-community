package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import io.paritytech.polkadotapp.tools_passkeys_webauthn.createWebAuthnJson
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnAttestationResponse
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnCreationOptions
import io.paritytech.polkadotapp.tools_passkeys_webauthn.model.WebAuthnRequestOptions
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val RP_ID = "wallet.example.org"

// Noon UTC, so the local date is 26 Nov 2026 in every zone from UTC-12 to UTC+11.
private const val CREATED_AT = 1_795_694_400_000L
private const val WALLET_PRF_SALT_HEX = "7a0b0fb21e0cb980458f5d39bb4aca2698ac489327a15d4d113f5d160f85818e"

class PasskeyRequestsTest {
    private val requests = PasskeyRequests(walletPasskeyConfig(RP_ID))
    private val json = createWebAuthnJson()
    private val prfOutput = ByteArray(32) { 9 }

    @Test
    fun `registration request names the RP ID and requires a discoverable verified passkey`() {
        val request = encodeCreation(requests.creationOptions(CREATED_AT))
        val authenticatorSelection = request.objectAt("authenticatorSelection")

        assertEquals(RP_ID, request.objectAt("rp").stringAt("id"))
        assertEquals("required", authenticatorSelection.stringAt("residentKey"))
        assertEquals("required", authenticatorSelection.stringAt("userVerification"))
        assertEquals("none", request.stringAt("attestation"))
    }

    @Test
    fun `registration request evaluates the wallet salt`() {
        val request = encodeCreation(requests.creationOptions(CREATED_AT))

        assertEquals(base64Url(hexBytes(WALLET_PRF_SALT_HEX)), prfSaltOf(request))
    }

    @Test
    fun `registration request names the passkey after the wallet and its creation date`() {
        val user = encodeCreation(requests.creationOptions(CREATED_AT)).objectAt("user")

        assertEquals("Polkadot App wallet · 26 Nov 2026", user.stringAt("name"))
        assertEquals("Polkadot App wallet · 26 Nov 2026", user.stringAt("displayName"))
    }

    @Test
    fun `registration request has a random 16-byte user ID`() {
        val firstUserId = requests.creationOptions(CREATED_AT).user.id
        val secondUserId = requests.creationOptions(CREATED_AT).user.id

        assertEquals(16, firstUserId.size)
        assertFalse(firstUserId.contentEquals(secondUserId))
    }

    @Test
    fun `discoverable assertion request allows any passkey and evaluates the wallet salt`() {
        val request = encodeRequest(requests.assertionOptions(allowed = null))

        assertEquals(RP_ID, request.stringAt("rpId"))
        assertFalse(request.containsKey("allowCredentials"))
        assertEquals("required", request.stringAt("userVerification"))
        assertEquals(base64Url(hexBytes(WALLET_PRF_SALT_HEX)), prfSaltOf(request))
    }

    @Test
    fun `assertion request for one passkey allows only that passkey`() {
        val request = encodeRequest(requests.assertionOptions(PasskeyCredentialId(CREDENTIAL_ID)))

        assertEquals(listOf(CREDENTIAL_ID), allowedIdsOf(request))
        assertEquals(base64Url(hexBytes(WALLET_PRF_SALT_HEX)), prfSaltOf(request))
    }

    @Test
    fun `presence request allows only the named passkey and asks for no PRF output`() {
        val request = encodeRequest(requests.presenceOptions(PasskeyCredentialId(CREDENTIAL_ID)))

        assertEquals(RP_ID, request.stringAt("rpId"))
        assertEquals(listOf(CREDENTIAL_ID), allowedIdsOf(request))
        assertEquals("preferred", request.stringAt("userVerification"))
        assertFalse(request.containsKey("extensions"))
    }

    @Test
    fun `registration reads the AAGUID from authenticatorData`() {
        val response = registrationResponse(authenticatorDataResponse(GPM_AAGUID), prfOutput)

        val output = requests.registrationOutput(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    @Test
    fun `registration reads the AAGUID from the attestation object`() {
        val response = registrationResponse(attestationObjectResponse(GPM_AAGUID), prfOutput)

        val output = requests.registrationOutput(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
    }

    @Test
    fun `registration with an unreadable attestation object is unavailable`() {
        val unreadable = WebAuthnAttestationResponse(authenticatorData = null, attestationObject = ByteArray(8))
        val response = registrationResponse(unreadable, prfOutput)

        assertUnavailable(requests.registrationOutput(response))
    }

    @Test
    fun `registration without a PRF output is unavailable`() {
        val response = registrationResponse(authenticatorDataResponse(GPM_AAGUID), prfOutput = null)

        assertUnavailable(requests.registrationOutput(response))
    }

    @Test
    fun `registration by another passkey provider is unavailable`() {
        val response = registrationResponse(authenticatorDataResponse(OTHER_AAGUID), prfOutput)

        assertUnavailable(requests.registrationOutput(response))
    }

    @Test
    fun `assertion without a PRF output is unavailable`() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput = null)

        assertUnavailable(requests.assertionOutput(response))
    }

    @Test
    fun `assertion with a PRF output of the wrong size is unavailable`() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput = ByteArray(16))

        assertUnavailable(requests.assertionOutput(response))
    }

    @Test
    fun `assertion without a credential id is unavailable`() {
        val response = authenticationResponse(id = "", prfOutput)

        assertUnavailable(requests.assertionOutput(response))
    }

    @Test
    fun `assertion returns the responding passkey and its PRF output`() {
        val response = authenticationResponse(CREDENTIAL_ID, prfOutput)

        val output = requests.assertionOutput(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    private fun encodeCreation(options: WebAuthnCreationOptions): JsonObject {
        return json.encodeToJsonElement(WebAuthnCreationOptions.serializer(), options).jsonObject
    }

    private fun encodeRequest(options: WebAuthnRequestOptions): JsonObject {
        return json.encodeToJsonElement(WebAuthnRequestOptions.serializer(), options).jsonObject
    }

    private fun prfSaltOf(request: JsonObject): String {
        return request.objectAt("extensions").objectAt("prf").objectAt("eval").stringAt("first")
    }

    private fun allowedIdsOf(request: JsonObject): List<String> {
        return request.getValue("allowCredentials").jsonArray.map { it.jsonObject.stringAt("id") }
    }

    private fun assertUnavailable(result: Result<*>) {
        val error = result.exceptionOrNull()
        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
    }
}

private fun JsonObject.objectAt(key: String): JsonObject = getValue(key).jsonObject

private fun JsonObject.stringAt(key: String): String = getValue(key).jsonPrimitive.content
