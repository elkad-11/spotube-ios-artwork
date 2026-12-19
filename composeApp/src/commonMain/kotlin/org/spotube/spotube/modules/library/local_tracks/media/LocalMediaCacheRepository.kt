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

import androidx.datastore.preferences.core.edit
import org.spotube.spotube.core.db.Database
import org.spotube.spotube.core.db.DatabaseKeys
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class LocalMediaCacheRepository(private val database: Database) {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    /** Covers live as files; the index only keeps their keys, so there is no byte budget. */
    private val covers = CoverStore()

    val cacheFlow: Flow<LocalMediaCache> = database.localMediaDataStore.data.map { prefs ->
        prefs[DatabaseKeys.LOCAL_MEDIA_CACHE_STATE_KEY]?.let { raw ->
            runCatching {
                json.decodeFromString<LocalMediaCache>(raw)
            }.getOrDefault(LocalMediaCache())
        } ?: LocalMediaCache()
    }.map { it.withCoversLoaded() }

    suspend fun save(cache: LocalMediaCache) {
        val stored = cache.withCoversStored()
        database.localMediaDataStore.edit { prefs ->
            prefs[DatabaseKeys.LOCAL_MEDIA_CACHE_STATE_KEY] = json.encodeToString(stored)
            prefs[DatabaseKeys.LOCAL_MEDIA_LAST_SCAN_AT_KEY] = cache.indexedAtEpochMs
        }
    }

    /** Writes every cover to the store, keeps its key in the index and drops the bytes. */
    private fun LocalMediaCache.withCoversStored(): LocalMediaCache {
        val used = hashSetOf<String>()
        val storedFolders = folders.map { folder ->
            folder.copy(tracks = folder.tracks.map { track ->
                val bytes = track.coverBytes
                val key = if (bytes != null && bytes.isNotEmpty()) {
                    covers.put(bytes) ?: track.coverKey
                } else {
                    track.coverKey
                }
                key?.let(used::add)
                track.copy(coverKey = key, coverBytes = null)
            })
        }
        covers.retain(used)
        return copy(folders = storedFolders)
    }

    /** Reads each track's cover back out of the store, so the rest of the app sees the bytes. */
    private fun LocalMediaCache.withCoversLoaded(): LocalMediaCache = copy(
        folders = folders.map { folder ->
            folder.copy(tracks = folder.tracks.map { track ->
                val key = track.coverKey
                if (track.coverBytes != null || key == null) track
                else track.copy(coverBytes = covers.get(key))
            })
        })

    companion object {
        /**
         * Kept for the serialization tests: nothing bounds the cover bytes any more, they are files
         * now (see [CoverStore]).
         */
        internal const val MAX_PERSISTED_COVER_BYTES = 4L * 1024 * 1024
    }
}

/**
 * DataStore reads the whole preferences file into heap at once (and drops files over 8 MB).
 * Cap persisted embedded cover bytes so large libraries never OOM when saving or loading (#3260).
 */
internal fun boundCacheCovers(
    cache: LocalMediaCache,
    maxCoverBytes: Long = LocalMediaCacheRepository.MAX_PERSISTED_COVER_BYTES
): LocalMediaCache {
    var used = 0L
    val trimmedFolders = cache.folders.map { folder ->
        val trimmedTracks = folder.tracks.map { track ->
            val cover = track.coverBytes
            if (cover == null) {
                track
            } else if (used + cover.size <= maxCoverBytes) {
                used += cover.size
                track
            } else {
                track.copy(coverBytes = null)
            }
        }
        folder.copy(tracks = trimmedTracks)
    }
    return cache.copy(folders = trimmedFolders)
}
