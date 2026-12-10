package org.jellyfin.androidtv.ui.home

import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import java.util.UUID

/** Membership comes from Jellyfin metadata, never from artwork or a guessed deletion date. */
data class LeavingSoonSource(val kind: Kind, val value: String, val name: String) {
	enum class Kind { TAG, COLLECTION, ENHANCED }

	fun query(userId: UUID, startIndex: Int = 0, limit: Int = PAGE_SIZE): GetItemsRequest {
		require(value.isNotBlank())
		require(kind != Kind.ENHANCED) // Plugin feeds must never become an unfiltered /Items query.
		require(startIndex >= 0 && limit in 1..100)
		// Jellyfin uses a pipe-delimited tag filter. Never turn one label into multiple matches.
		require(kind != Kind.TAG || '|' !in value)
		return GetItemsRequest(
			userId = userId,
			parentId = if (kind == Kind.COLLECTION) UUID.fromString(value) else null,
			tags = if (kind == Kind.TAG) listOf(value) else null,
			recursive = kind == Kind.TAG,
			includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
			fields = ItemRepository.browseFields,
			sortBy = listOf(ItemSortBy.SORT_NAME),
			sortOrder = listOf(SortOrder.ASCENDING),
			startIndex = startIndex,
			limit = limit,
			enableTotalRecordCount = true,
		)
	}

	companion object {
		const val PAGE_SIZE = 40

		/** Suggest likely rotation sources first without choosing one on the user's behalf. */
		fun isSuggested(name: String): Boolean = name.trim().lowercase() in setOf(
			"rotate", "je arr tag: rotate", "leaving soon", "last chance",
		)
	}
}
