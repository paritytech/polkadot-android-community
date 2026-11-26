package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.error.PasskeyError
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

private const val RP_ID = "wallet.example.org"

// Noon UTC, so the local date is 26 Nov 2026 in every zone from UTC-12 to UTC+11.
private const val CREATED_AT = 1_795_694_400_000L
private const val WALLET_PRF_SALT_HEX = "7a0b0fb21e0cb980458f5d39bb4aca2698ac489327a15d4d113f5d160f85818e"

class PasskeyRequestsTest {
    private val requests = PasskeyRequests(walletPasskeyConfig(RP_ID))
    private val prfOutput = ByteArray(32) { 9 }

    @Test
    fun `registration request names the RP ID and requires a discoverable verified passkey`() {
        val request = parse(requests.registrationJson(CREATED_AT))

        assertEquals(RP_ID, request.getAsJsonObject("rp")["id"].asString)
        assertEquals("required", request.getAsJsonObject("authenticatorSelection")["residentKey"].asString)
        assertEquals("required", request.getAsJsonObject("authenticatorSelection")["userVerification"].asString)
        assertEquals("none", request["attestation"].asString)
    }

    @Test
    fun `registration request evaluates the wallet salt`() {
        val request = parse(requests.registrationJson(CREATED_AT))

        assertEquals(base64Url(hexBytes(WALLET_PRF_SALT_HEX)), prfSaltOf(request))
    }

    @Test
    fun `registration request names the passkey after the wallet and its creation date`() {
        val user = parse(requests.registrationJson(CREATED_AT)).getAsJsonObject("user")

        assertEquals("Polkadot App wallet · 26 Nov 2026", user["name"].asString)
        assertEquals("Polkadot App wallet · 26 Nov 2026", user["displayName"].asString)
    }

    @Test
    fun `registration request has a random 16-byte user ID`() {
        val firstUserId = userIdOf(requests.registrationJson(CREATED_AT))
        val secondUserId = userIdOf(requests.registrationJson(CREATED_AT))

        assertEquals(16, Base64.getUrlDecoder().decode(firstUserId).size)
        assertNotEquals(firstUserId, secondUserId)
    }

    @Test
    fun `discoverable assertion request allows any passkey and evaluates the wallet salt`() {
        val request = parse(requests.assertionJson(allowed = null))

        assertEquals(RP_ID, request["rpId"].asString)
        assertFalse(request.has("allowCredentials"))
        assertEquals("required", request["userVerification"].asString)
        assertEquals(base64Url(hexBytes(WALLET_PRF_SALT_HEX)), prfSaltOf(request))
    }

    @Test
    fun `assertion request for one passkey allows only that passkey`() {
        val request = parse(requests.assertionJson(PasskeyCredentialId(CREDENTIAL_ID)))

        assertEquals(listOf(CREDENTIAL_ID), allowedIdsOf(request))
        assertEquals(base64Url(hexBytes(WALLET_PRF_SALT_HEX)), prfSaltOf(request))
    }

    @Test
    fun `presence request allows only the named passkey and asks for no PRF output`() {
        val request = parse(requests.presenceJson(PasskeyCredentialId(CREDENTIAL_ID)))

        assertEquals(RP_ID, request["rpId"].asString)
        assertEquals(listOf(CREDENTIAL_ID), allowedIdsOf(request))
        assertEquals("preferred", request["userVerification"].asString)
        assertNull(request["extensions"])
    }

    @Test
    fun `registration reads the AAGUID from authenticatorData`() {
        val response = passkeyResponseJson(authenticatorDataResponse(GPM_AAGUID), prfOutput)

        val output = requests.parseRegistration(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    @Test
    fun `registration reads the AAGUID from the attestation object`() {
        val response = passkeyResponseJson(attestationObjectResponse(GPM_AAGUID), prfOutput)

        val output = requests.parseRegistration(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
    }

    @Test
    fun `registration without a PRF output is unavailable`() {
        val response = passkeyResponseJson(authenticatorDataResponse(GPM_AAGUID), prfOutput = null)

        assertUnavailable(requests.parseRegistration(response))
    }

    @Test
    fun `registration by another passkey provider is unavailable`() {
        val response = passkeyResponseJson(authenticatorDataResponse(OTHER_AAGUID), prfOutput)

        assertUnavailable(requests.parseRegistration(response))
    }

    @Test
    fun `assertion without a PRF output is unavailable`() {
        val response = passkeyResponseJson(JsonObject(), prfOutput = null)

        assertUnavailable(requests.parseAssertion(response))
    }

    @Test
    fun `assertion with a PRF output of the wrong size is unavailable`() {
        val response = passkeyResponseJson(JsonObject(), prfOutput = ByteArray(16))

        assertUnavailable(requests.parseAssertion(response))
    }

    @Test
    fun `assertion returns the responding passkey and its PRF output`() {
        val response = passkeyResponseJson(JsonObject(), prfOutput)

        val output = requests.parseAssertion(response).getOrThrow()

        assertEquals(PasskeyCredentialId(CREDENTIAL_ID), output.passkeyId)
        assertArrayEquals(prfOutput, output.prfOutput)
    }

    private fun parse(json: String): JsonObject = JsonParser.parseString(json).asJsonObject

    private fun prfSaltOf(request: JsonObject): String {
        return request.getAsJsonObject("extensions").getAsJsonObject("prf").getAsJsonObject("eval")["first"].asString
    }

    private fun allowedIdsOf(request: JsonObject): List<String> {
        return request.getAsJsonArray("allowCredentials").map { it.asJsonObject["id"].asString }
    }

    private fun userIdOf(registrationJson: String): String {
        return parse(registrationJson).getAsJsonObject("user")["id"].asString
    }

    private fun assertUnavailable(result: Result<*>) {
        val error = result.exceptionOrNull()
        assertTrue("Expected PasskeyError.Unavailable, got $error", error is PasskeyError.Unavailable)
    }
}
