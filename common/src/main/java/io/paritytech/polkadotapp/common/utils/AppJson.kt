package io.paritytech.polkadotapp.common.utils

import kotlinx.serialization.json.Json

// Absent optional fields stay absent instead of being written as null; some formats, like WebAuthn options, reject nulls.
fun createAppJson(): Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}
