package com.audiofolder.player.util

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

object StableIdGenerator {

    fun playlistId(rootTreeUri: String, folderDocumentId: String): String {
        return sha256Hex("playlist|$rootTreeUri|$folderDocumentId")
    }

    fun audioId(playlistId: String, fileDocumentId: String): String {
        return sha256Hex("audio|$playlistId|$fileDocumentId")
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                if (value < 0x10) append('0')
                append(value.toString(16))
            }
        }
    }
}
