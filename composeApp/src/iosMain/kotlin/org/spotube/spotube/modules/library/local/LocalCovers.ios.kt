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

package org.spotube.spotube.modules.library.local

import org.spotube.spotube.modules.library.local_tracks.media.coverThumbnail

/**
 * Playlist covers are persisted in the preferences JSON, so shrink them to a small JPEG first (see
 * #3193), exactly like the Android and desktop implementations. Refusing oversized images instead
 * left every large embedded cover , most downloaded tracks , with no artwork in the local library.
 */
actual fun encodeLocalCoverThumbnail(bytes: ByteArray): ByteArray? =
    coverThumbnail(bytes, LOCAL_PLAYLIST_COVER_SIZE.toDouble())
        // A cover the downscaler cannot read must not become no cover at all: fall back to the
        // original image when it is small enough to have been kept before this change.
        ?: bytes.takeIf { it.isNotEmpty() && it.size <= MAX_PASSTHROUGH_COVER_BYTES }

private const val MAX_PASSTHROUGH_COVER_BYTES = 512 * 1024
