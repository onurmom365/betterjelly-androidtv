package org.jellyfin.androidtv.ui.home

import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.Session
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.extensions.filterApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.userViewsApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ItemSortBy
import kotlin.time.Duration.Companion.seconds

/** User-driven read-only source discovery, using only the signed-in Jellyfin account. */
class LeavingSoonSourcePicker(
	private val fragment: Fragment,
	private val api: ApiClient,
	private val sessions: SessionRepository,
	private val onSelected: () -> Unit,
) {
	private var job: Job? = null
	private var dialog: AlertDialog? = null

	fun show() {
		val session = sessions.currentSession.value ?: return
		close()
		dialog = AlertDialog.Builder(fragment.requireContext())
			.setTitle(R.string.leaving_soon_source)
			.setItems(arrayOf(fragment.getString(R.string.leaving_soon_enhanced), fragment.getString(R.string.leaving_soon_tag), fragment.getString(R.string.leaving_soon_collection))) { _, index ->
				if (index == 0) preview(session, LeavingSoonSource(LeavingSoonSource.Kind.ENHANCED, "enhanced", fragment.getString(R.string.leaving_soon_enhanced)))
				else load(session, if (index == 1) LeavingSoonSource.Kind.TAG else LeavingSoonSource.Kind.COLLECTION)
			}
			.setNegativeButton(android.R.string.cancel, null).show()
	}

	fun close() {
		job?.cancel()
		dialog?.dismiss()
		dialog = null
	}

	private fun current(session: Session): Boolean = fragment.isAdded && fragment.view != null &&
		sessions.currentSession.value?.let { it.serverId == session.serverId && it.userId == session.userId } == true

	private fun load(session: Session, kind: LeavingSoonSource.Kind) {
		job?.cancel()
		dialog = AlertDialog.Builder(fragment.requireContext()).setTitle(R.string.leaving_soon_source)
			.setMessage(R.string.leaving_soon_loading).setNegativeButton(android.R.string.cancel) { _, _ -> job?.cancel() }
			.setOnCancelListener { job?.cancel() }.show()
		job = fragment.viewLifecycleOwner.lifecycleScope.launch {
			try {
				val sources = withTimeoutOrNull(20.seconds) {
					withContext(Dispatchers.IO) { sources(session, kind) }
				} ?: error("Source lookup timed out")
				if (!current(session)) return@launch
				dialog?.dismiss()
				if (sources.isEmpty()) {
					message(R.string.leaving_soon_no_sources)
					return@launch
				}
				val sorted = sources.sortedWith(compareByDescending<LeavingSoonSource> { LeavingSoonSource.isSuggested(it.name) }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
				dialog = AlertDialog.Builder(fragment.requireContext()).setTitle(R.string.leaving_soon_source)
					.setItems(sorted.map { it.name }.toTypedArray()) { _, index -> preview(session, sorted[index]) }
					.setNegativeButton(android.R.string.cancel, null).show()
			} catch (cancelled: CancellationException) {
				throw cancelled
			} catch (_: Exception) {
				if (current(session)) { dialog?.dismiss(); message(R.string.leaving_soon_source_error) }
			}
		}
	}

	private suspend fun sources(session: Session, kind: LeavingSoonSource.Kind): List<LeavingSoonSource> {
		if (kind == LeavingSoonSource.Kind.TAG) {
			return LeavingSoonTagDiscovery(
				libraryIds = { userId ->
					api.userViewsApi.getUserViews(userId = userId).content.items
						.filter { it.collectionType == null || it.collectionType in setOf(CollectionType.MOVIES, CollectionType.TVSHOWS) }
						.map { it.id }
				},
				tags = { userId, parentId ->
					api.filterApi.getQueryFiltersLegacy(userId = userId, parentId = parentId,
						includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)).content.tags.orEmpty()
				},
			).discover(session.userId)
				.map { LeavingSoonSource(kind, it, it) }
		}
		val collections = mutableListOf<LeavingSoonSource>()
		var offset = 0
		do {
			val result = api.itemsApi.getItems(userId = session.userId, includeItemTypes = listOf(BaseItemKind.BOX_SET),
				recursive = true, sortBy = listOf(ItemSortBy.SORT_NAME), startIndex = offset, limit = 100).content
			collections += result.items.map { LeavingSoonSource(kind, it.id.toString(), it.name.orEmpty()) }
			offset += result.items.size
		} while (result.items.isNotEmpty() && offset < result.totalRecordCount)
		return collections.distinctBy { it.value }
	}

	private fun preview(session: Session, source: LeavingSoonSource) {
		dialog = AlertDialog.Builder(fragment.requireContext()).setTitle(source.name)
			.setMessage(R.string.leaving_soon_loading).setNegativeButton(android.R.string.cancel) { _, _ -> job?.cancel() }
			.setOnCancelListener { job?.cancel() }.show()
		job = fragment.viewLifecycleOwner.lifecycleScope.launch {
			try {
				val result = withTimeoutOrNull(20.seconds) {
					withContext(Dispatchers.IO) {
						if (source.kind == LeavingSoonSource.Kind.ENHANCED) EnhancedLeavingSoon.read(api)
						else api.itemsApi.getItems(source.query(session.userId, limit = 1)).content
					}
				} ?: error("Preview timed out")
				if (!current(session)) return@launch
				dialog?.dismiss()
				dialog = AlertDialog.Builder(fragment.requireContext()).setTitle(source.name)
					.setMessage(fragment.getString(R.string.leaving_soon_preview, result.totalRecordCount))
					.setPositiveButton(R.string.leaving_soon_use_source) { _, _ ->
						if (current(session)) {
							LeavingSoonSettings(fragment.requireContext()).select(session, source)
							onSelected()
						}
					}.setNegativeButton(android.R.string.cancel, null).show()
			} catch (cancelled: CancellationException) {
				throw cancelled
			} catch (error: Exception) {
				if (current(session)) {
					dialog?.dismiss()
					message(if (source.kind == LeavingSoonSource.Kind.ENHANCED && error is InvalidStatusException && error.status == 404)
						R.string.leaving_soon_enhanced_missing else R.string.leaving_soon_source_error)
				}
			}
		}
	}

	private fun message(message: Int) {
		dialog = AlertDialog.Builder(fragment.requireContext()).setTitle(R.string.leaving_soon_source)
			.setMessage(message).setPositiveButton(android.R.string.ok, null).show()
	}
}
