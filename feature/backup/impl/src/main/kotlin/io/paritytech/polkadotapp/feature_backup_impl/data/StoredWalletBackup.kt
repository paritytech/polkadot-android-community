package io.paritytech.polkadotapp.feature_backup_impl.data

import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyPresence
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.time.Instant

private val walletBackupJson: Json = Json { ignoreUnknownKeys = true }

internal fun WalletBackup.encodeToJson(): String {
    val stored = toStored()

    return walletBackupJson.encodeToString(StoredWalletBackup.serializer(), stored)
}

internal fun decodeWalletBackup(json: String): Result<WalletBackup> = runCatching {
    walletBackupJson.decodeFromString(StoredWalletBackup.serializer(), json).toDomain()
}

@Serializable
private sealed interface StoredWalletBackup {
    @Serializable
    @SerialName("passkey")
    class Passkey(
        val id: String,
        val presence: PasskeyPresence,
        val checkedAtMillis: Long,
        val isPhraseConfirmed: Boolean,
    ) : StoredWalletBackup

    @Serializable
    @SerialName("generated_phrase")
    data object GeneratedPhrase : StoredWalletBackup

    @Serializable
    @SerialName("imported_phrase")
    data object ImportedPhrase : StoredWalletBackup
}

private fun WalletBackup.toStored(): StoredWalletBackup = when (this) {
    is WalletBackup.Passkey -> StoredWalletBackup.Passkey(
        id = id.base64Url,
        presence = lastCheck.presence,
        checkedAtMillis = lastCheck.checkedAt.toEpochMilliseconds(),
        isPhraseConfirmed = isPhraseConfirmed,
    )
    WalletBackup.GeneratedPhrase -> StoredWalletBackup.GeneratedPhrase
    WalletBackup.ImportedPhrase -> StoredWalletBackup.ImportedPhrase
}

private fun StoredWalletBackup.toDomain(): WalletBackup = when (this) {
    is StoredWalletBackup.Passkey -> WalletBackup.Passkey(
        id = PasskeyCredentialId(id),
        lastCheck = PasskeyCheck(presence, Instant.fromEpochMilliseconds(checkedAtMillis)),
        isPhraseConfirmed = isPhraseConfirmed,
    )
    StoredWalletBackup.GeneratedPhrase -> WalletBackup.GeneratedPhrase
    StoredWalletBackup.ImportedPhrase -> WalletBackup.ImportedPhrase
}
