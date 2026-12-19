/*
 * Copyright (C) 2026 Kingkor Roy Tirtho and Spotube Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.spotube.spotube.modules.library.local_tracks.media

import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import org.spotube.spotube.core.paths.Paths

/**
 * Covers of the local library, kept as one file per distinct image under the app cache.
 *
 * The index used to carry the cover bytes inside its preferences JSON with a 2 MB budget, which
 * silently dropped the artwork of every track past the budget (DataStore reads that whole file into
 * memory and refuses ones over 8 MB, so it could not simply be raised). Covers now live here,
 * named by the hash of the image, so every track of an album shares one file, the index only keeps
 * the hash, and there is no budget at all: the preferences file stays a few hundred kilobytes
 * however large the library is.
 */
internal class CoverStore(
    private val directory: Path = (Paths().getApplicationCacheDirPath() + "/library-covers").toPath()) {
    private val fileSystem = FileSystem.SYSTEM

    /** The store key of [bytes]: the SHA-256 of the image itself, so equal covers share a file. */
    fun keyFor(bytes: ByteArray): String = bytes.toByteString().sha256().hex()

    /** Stores [bytes] and returns its key; null when the file could not be written. */
    fun put(bytes: ByteArray): String? = runCatching {
        if (bytes.isEmpty()) return null
        val key = keyFor(bytes)
        val file = fileOf(key)
        if (!fileSystem.exists(file)) {
            fileSystem.createDirectories(directory)
            fileSystem.write(file) { write(bytes) }
        }
        key
    }.getOrNull()

    /** The image stored under [key], or null when it is gone. */
    fun get(key: String): ByteArray? = runCatching {
        val file = fileOf(key)
        if (!fileSystem.exists(file)) return null
        fileSystem.read(file) { readByteArray() }
    }.getOrNull()

    /** Deletes every stored image whose key is not in [keys]. */
    fun retain(keys: Set<String>) {
        runCatching {
            if (!fileSystem.exists(directory)) return
            fileSystem.list(directory).forEach { path ->
                val name = path.name.removeSuffix(COVER_EXTENSION)
                if (name !in keys) runCatching { fileSystem.delete(path) }
            }
        }
    }

    private fun fileOf(key: String): Path = directory / (key + COVER_EXTENSION)

    private companion object {
        const val COVER_EXTENSION = ".img"
    }
}
