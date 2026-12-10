package org.jellyfin.androidtv.ui.home

import java.util.UUID

/** Older Jellyfin filter implementations may return no tags for the virtual user root. */
class LeavingSoonTagDiscovery(
	private val libraryIds: suspend (UUID) -> List<UUID>,
	private val tags: suspend (UUID, UUID?) -> List<String>,
) {
	suspend fun discover(userId: UUID): List<String> {
		val root = usable(tags(userId, null))
		if (root.isNotEmpty()) return root
		// Only query libraries returned for this user, never an unscoped/admin library listing.
		return usable(libraryIds(userId).distinct().flatMap { parentId -> tags(userId, parentId) })
	}

	private fun usable(tags: List<String>) = tags.filter { it.isNotBlank() && '|' !in it }.distinctBy { it.lowercase() }
}
