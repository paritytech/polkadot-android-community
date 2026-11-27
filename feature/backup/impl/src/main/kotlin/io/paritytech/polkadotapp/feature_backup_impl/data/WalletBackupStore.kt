package io.paritytech.polkadotapp.feature_backup_impl.data

import io.paritytech.polkadotapp.common.data.storage.SingleValueStorage
import io.paritytech.polkadotapp.common.data.storage.SingleValueStorageFactory
import io.paritytech.polkadotapp.common.data.storage.preferences.store.PreferencesSingleValueSerializer
import io.paritytech.polkadotapp.common.utils.flatten
import io.paritytech.polkadotapp.common.utils.logFailure
import io.paritytech.polkadotapp.common.utils.runCancellableCatching
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private const val WALLET_BACKUP_KEY = "wallet_backup"
private const val PASSKEY_CHECK_KEY = "wallet_passkey_check"
private const val PHRASE_CONFIRMED_KEY = "wallet_phrase_confirmed"

@Singleton
class WalletBackupStore @Inject constructor(
    storageFactory: SingleValueStorageFactory,
    json: Json,
) {
    private val recordStorage: SingleValueStorage<StoredWalletBackup> = storageFactory.preferences(
        key = WALLET_BACKUP_KEY,
        default = null,
        serializer = PreferencesSingleValueSerializer.json(json, StoredWalletBackup.serializer()),
    )
    private val checkStorage: SingleValueStorage<StoredPasskeyCheck> = storageFactory.preferences(
        key = PASSKEY_CHECK_KEY,
        default = null,
        serializer = PreferencesSingleValueSerializer.json(json, StoredPasskeyCheck.serializer()),
    )
    private val phraseConfirmedStorage: SingleValueStorage<Boolean> = storageFactory.preferences(
        key = PHRASE_CONFIRMED_KEY,
        default = false,
        serializer = PreferencesSingleValueSerializer.json(json, Boolean.serializer()),
    )

    fun observe(): Flow<WalletBackup> {
        return combine(
            recordStorage.valueFlow(),
            checkStorage.valueFlow(),
            phraseConfirmedStorage.valueFlow(),
        ) { record, check, isPhraseConfirmed ->
            mergeWalletBackup(record, check, isPhraseConfirmed == true).orImportedPhrase()
        }.catch { error ->
            Timber.e(error, "Undecodable wallet backup record, treating it as an imported phrase")
            emit(WalletBackup.ImportedPhrase)
        }
    }

    suspend fun read(): Result<WalletBackup> {
        return runCancellableCatching { readStored() }.flatten()
    }

    // The record goes last, so a new record is never read with the previous wallet's check or confirmation.
    suspend fun save(backup: WalletBackup): Result<Unit> = runCancellableCatching {
        saveWalletFields(backup)
        recordStorage.saveValue(backup.toStored())
    }

    suspend fun recordPasskeyCheck(check: PasskeyCheck): Result<Unit> {
        return runCancellableCatching { checkStorage.saveValue(check.toStored()) }
    }

    suspend fun confirmPhraseWrittenDown(): Result<Unit> {
        return runCancellableCatching { phraseConfirmedStorage.saveValue(true) }
    }

    private suspend fun readStored(): Result<WalletBackup> {
        val record = recordStorage.getValue()
        val check = checkStorage.getValue()
        val isPhraseConfirmed = phraseConfirmedStorage.getValue() == true

        return mergeWalletBackup(record, check, isPhraseConfirmed)
    }

    private suspend fun saveWalletFields(backup: WalletBackup) {
        if (backup !is WalletBackup.Passkey) {
            checkStorage.removeValue()
            phraseConfirmedStorage.removeValue()
            return
        }

        checkStorage.saveValue(backup.lastCheck.toStored())
        phraseConfirmedStorage.saveValue(backup.isPhraseConfirmed)
    }
}

private fun Result<WalletBackup>.orImportedPhrase(): WalletBackup {
    return logFailure("Unreadable wallet backup record, treating it as an imported phrase")
        .getOrDefault(WalletBackup.ImportedPhrase)
}
