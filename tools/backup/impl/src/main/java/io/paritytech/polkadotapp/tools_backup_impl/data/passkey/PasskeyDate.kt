package io.paritytech.polkadotapp.tools_backup_impl.data.passkey

import io.paritytech.polkadotapp.common.domain.model.Timestamp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// The rest of the passkey name is English, so the date stays English whatever the phone's language is.
private val passkeyDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

internal fun formatPasskeyDate(timestamp: Timestamp): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
    return passkeyDateFormatter.format(date)
}
