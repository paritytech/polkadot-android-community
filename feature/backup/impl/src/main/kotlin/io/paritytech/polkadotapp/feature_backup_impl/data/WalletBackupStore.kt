package io.paritytech.polkadotapp.feature_backup_impl.data

import io.paritytech.polkadotapp.common.data.storage.SingleValueStorage
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.utils.flatMap
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import io.paritytech.polkadotapp.feature_backup_impl.di.WalletBackupJson
import io.paritytech.polkadotapp.tools_backup_api.domain.PasskeyCredentialId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private const val WALLET_BACKUP_KEY = "wallet_backup"

@Singleton
class WalletBackupStore @Inject constructor(
    storageFactory: SingleValueStorageFactory,
    @WalletBackupJson private val json: Json,
) {
    private val storage: SingleValueStorage<String> = storageFactory.preferences(
        key = WALLET_BACKUP_KEY,
        default = null,
        serializer = PreferencesSingleValueSerializer.from(toString = { it }, fromString = { it }),
    )
    private val writeMutex = Mutex()

    fun observe(): Flow<WalletBackup> = storage.valueFlow().map { stored -> json.decodeOrImportedPhrase(stored) }

    suspend fun read(): Result<WalletBackup> {
        return runCancellableCatching { storage.getValue() }.flatMap { stored -> json.decodeStored(stored) }
    }

    suspend fun save(backup: WalletBackup): Result<Unit> = writeMutex.withLock { write(backup) }

    suspend fun recordPasskeyCheck(id: PasskeyCredentialId, check: PasskeyCheck): Result<Unit> {
        return updatePasskey { passkey ->
            val isCheckedPasskey = passkey.id == id
            if (isCheckedPasskey) passkey.copy(lastCheck = check) else null
        }
    }

    suspend fun confirmPhraseWrittenDown(): Result<Unit> {
        return updatePasskey { passkey -> passkey.copy(isPhraseConfirmed = true) }
    }

    private suspend fun updatePasskey(transform: (WalletBackup.Passkey) -> WalletBackup.Passkey?): Result<Unit> {
        return writeMutex.withLock {
            read().flatMap { backup -> writeUpdatedPasskey(backup, transform) }
        }
    }

    private suspend fun writeUpdatedPasskey(
        backup: WalletBackup,
        transform: (WalletBackup.Passkey) -> WalletBackup.Passkey?,
    ): Result<Unit> {
        if (backup !is WalletBackup.Passkey) return Result.success(Unit)

        val updated = transform(backup) ?: return Result.success(Unit)

        return write(updated)
    }

    private suspend fun write(backup: WalletBackup): Result<Unit> {
        val encoded = json.encodeWalletBackup(backup)

        return runCancellableCatching { storage.saveValue(encoded) }
    }
}

private fun Json.decodeStored(stored: String?): Result<WalletBackup> {
    if (stored == null) return Result.success(WalletBackup.ImportedPhrase)

    return decodeWalletBackup(stored)
}

private fun Json.decodeOrImportedPhrase(stored: String?): WalletBackup {
    return decodeStored(stored)
        .logFailure("Unreadable wallet backup record, treating it as an imported phrase")
        .getOrDefault(WalletBackup.ImportedPhrase)
}
