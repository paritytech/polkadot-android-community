package io.paritytech.polkadotapp.tools_passkeys_webauthn

import io.paritytech.polkadotapp.common.utils.mapError
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

fun createWebAuthnJson(): Json = Json {
    explicitNulls = false
    ignoreUnknownKeys = true
}

class MalformedWebAuthnResponseException(message: String) : IllegalStateException(message)

// The decoding error is not kept as the cause: its message can quote the response, PRF output included.
internal fun <T> Json.decodeWebAuthnResponse(
    deserializer: DeserializationStrategy<T>,
    responseJson: String,
): Result<T> {
    return runCancellableCatching { decodeFromString(deserializer, responseJson) }
        .mapError { error -> malformedResponse(deserializer, error) }
}

private fun malformedResponse(deserializer: DeserializationStrategy<*>, error: Throwable): Throwable {
    val expectedShape = deserializer.descriptor.serialName
    val failure = error::class.simpleName

    return MalformedWebAuthnResponseException("Expected a $expectedShape JSON, got one that fails with $failure")
}
