package io.paritytech.polkadotapp.app.root.domain.invite

import androidx.core.util.AtomicFile
import io.paritytech.polkadotapp.common.domain.model.AccountId
import io.paritytech.polkadotapp.common.domain.model.intoAccountId
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal data class PendingChatInvite(val peerAccountId: AccountId, val boundAccount: AccountId?)

internal enum class InstallInviteState {
    Unread,
    SupersededByTap,
    Read,
}

internal data class ChatInviteState(
    val pending: PendingChatInvite? = null,
    val install: InstallInviteState = InstallInviteState.Unread,
)

internal class ChatInviteStore(private val file: File) {
    private val legacyFile = AtomicFile(file)
    private val staged = File("${file.path}.new")

    fun read(): ChatInviteState = try {
        DataInputStream(legacyFile.openRead()).use { input ->
            val pending = if (input.available() > 1) {
                val peer = input.readAccountId()
                val boundAccount = if (input.readBoolean()) input.readAccountId() else null
                PendingChatInvite(peer, boundAccount)
            } else {
                null
            }
            // Old files have no final byte. Even an empty old file records an earlier explicit tap.
            val install = if (input.read() == ReferrerRead) InstallInviteState.Read else InstallInviteState.SupersededByTap
            ChatInviteState(pending, install)
        }
    } catch (_: FileNotFoundException) {
        ChatInviteState()
    } catch (_: EOFException) {
        ChatInviteState(install = InstallInviteState.SupersededByTap)
    }

    private fun DataInputStream.readAccountId(): AccountId = ByteArray(32).also(::readFully).intoAccountId()

    fun write(state: ChatInviteState) {
        val decision = when (state.install) {
            InstallInviteState.Unread -> error("An unread install invite has no persistent state")
            InstallInviteState.SupersededByTap -> SupersededByTap
            InstallInviteState.Read -> ReferrerRead
        }
        FileOutputStream(staged).use { stream ->
            val output = DataOutputStream(stream)
            state.pending?.let { invite ->
                output.write(invite.peerAccountId.value)
                output.writeBoolean(invite.boundAccount != null)
                invite.boundAccount?.let { output.write(it.value) }
            }
            output.writeByte(decision)
            stream.fd.sync()
        }
        Files.move(staged.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private companion object {
        const val SupersededByTap = 1
        const val ReferrerRead = 2
    }
}
