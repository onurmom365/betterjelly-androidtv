package org.jellyfin.androidtv.ui.home

import android.content.Context
import android.os.SystemClock
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import androidx.lifecycle.LifecycleCoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.ItemRowAdapter
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.androidtv.ui.presentation.TextItemPresenter
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import kotlin.time.Duration.Companion.seconds

/** A separately refreshed row so an initially empty rotation list can appear later. */
class LeavingSoonHomeRow(
	private val scope: LifecycleCoroutineScope,
	private val api: ApiClient,
	private val sessions: SessionRepository,
) : HomeFragmentRow {
	private lateinit var settings: LeavingSoonSettings
	private lateinit var rows: MutableObjectAdapter<Row>
	private lateinit var items: ItemRowAdapter
	private lateinit var row: ListRow
	private lateinit var emptyMessage: String
	private var emptyPlaceholder: ListRow? = null
	private var job: Job? = null
	private var identity: String? = null
	private var loaded = 0
	private var total = 0
	private var lastRefresh = 0L
	private var enhancedSnapshot: BaseItemDtoQueryResult? = null
	private var resumeAnchor: Row? = null
	private var libraryAnchor: Row? = null
	private var leadingRows: List<Row> = emptyList()

	fun placeAfter(resume: Row?, library: Row?, leading: List<Row>) {
		resumeAnchor = resume
		libraryAnchor = library
		leadingRows = leading
	}

	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		settings = LeavingSoonSettings(context)
		emptyMessage = context.getString(R.string.lbl_no_items)
		rows = rowsAdapter
		items = object : ItemRowAdapter(context, emptyList<BaseItemDto>(), cardPresenter, rowsAdapter, true) {
			override fun Retrieve() = refresh()
			override fun ReRetrieveIfNeeded() = false
			override fun loadMoreItemsIfNeeded(position: Int) {
				if (position >= loaded - 10 && loaded < total) load(append = true)
			}
		}
		row = ListRow(HeaderItem(context.getString(R.string.leaving_soon)), items)
		items.setRow(row)
		refresh()
	}

	fun refresh(force: Boolean = false) {
		if (!::settings.isInitialized) return
		load(append = false, force = force)
	}

	fun owns(adapter: ItemRowAdapter?) = ::items.isInitialized && items === adapter

	private fun load(append: Boolean, force: Boolean = false) {
		val session = sessions.currentSession.value
		val source = session?.let(settings::source)
		val nextIdentity = if (session != null && source != null && settings.enabled(session)) {
			"${session.serverId}/${session.userId}/${source.kind}/${source.value}"
		} else null
		if (identity != nextIdentity) {
			job?.cancel()
			identity = nextIdentity
			loaded = 0
			total = 0
			lastRefresh = 0
			enhancedSnapshot = null
			items.clear()
			hide()
		}
		if (session == null || source == null || nextIdentity == null || job?.isActive == true) return
		val now = SystemClock.elapsedRealtime()
		if (!append && !force && lastRefresh > 0 && now - lastRefresh < 30_000) return
		if (!append) lastRefresh = now
		val offset = if (append) loaded else 0
		job = scope.launch {
			try {
				val result = withTimeoutOrNull(20.seconds) {
					withContext(Dispatchers.IO) {
						if (source.kind == LeavingSoonSource.Kind.ENHANCED) {
							val snapshot = if (append) enhancedSnapshot ?: EnhancedLeavingSoon.read(api) else EnhancedLeavingSoon.read(api)
							snapshot.copy(items = snapshot.items.drop(offset).take(LeavingSoonSource.PAGE_SIZE)) to snapshot
						} else api.itemsApi.getItems(source.query(session.userId, offset)).content to null
					}
				} ?: error("Rotation list timed out")
				val (response, snapshot) = result
				// Ignore late responses after account/server/source changes.
				val current = sessions.currentSession.value
				if (current?.serverId != session.serverId || current.userId != session.userId ||
					settings.source(current) != source || !settings.enabled(current) || identity != nextIdentity) return@launch
				enhancedSnapshot = snapshot
				val updated = if (append) items.toList() else emptyList()
				items.replaceAll(updated + response.items.map { BaseItemDtoBaseRowItem(it) })
				loaded = offset + response.items.size
				total = if (response.items.isEmpty()) loaded else response.totalRecordCount
				items.setItemsLoaded(loaded)
				if (items.size() == 0) hide()
				else {
					if (rows.indexOf(row) == -1) {
						val index = leavingSoonInsertionIndex(rows.toList(), resumeAnchor, libraryAnchor, leadingRows)
						rows.add(index, row)
					}
					emptyPlaceholder?.let(rows::remove)
					emptyPlaceholder = null
				}
			} catch (cancelled: CancellationException) {
				throw cancelled
			} catch (_: Exception) {
				// Unavailable sources don't interrupt Home or leave a stale removal list visible.
				if (!append) {
					items.clear()
					hide()
					loaded = 0
					total = 0
					enhancedSnapshot = null
				}
			}
		}
	}

	private fun hide() {
		if (rows.size() > 1) {
			emptyPlaceholder?.let(rows::remove)
			emptyPlaceholder = null
		}
		// Leanback needs a focus target if this happens to be the only configured Home row.
		if (rows.indexOf(row) >= 0 && rows.size() == 1) {
			val message = MutableObjectAdapter<String>(TextItemPresenter()).apply {
				add(emptyMessage)
			}
			emptyPlaceholder = ListRow(null, message).also(rows::add)
		}
		rows.remove(row)
	}
}
