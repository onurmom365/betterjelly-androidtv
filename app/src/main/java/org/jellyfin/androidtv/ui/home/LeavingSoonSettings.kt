package org.jellyfin.androidtv.ui.home

import android.content.Context
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.Session

/** Local non-secret configuration; never writes shared web-client Home sections. */
class LeavingSoonSettings(context: Context) {
	private val preferences = context.getSharedPreferences("leaving_soon", Context.MODE_PRIVATE)
	private val defaultSource = LeavingSoonSource(LeavingSoonSource.Kind.ENHANCED, "enhanced", context.getString(R.string.leaving_soon_enhanced))

	private fun key(session: Session) = "${session.serverId}/${session.userId}/"
	fun enabled(session: Session) = preferences.getBoolean(key(session) + "enabled", true)
	fun setEnabled(session: Session, enabled: Boolean) {
		preferences.edit().putBoolean(key(session) + "enabled", enabled).apply()
	}

	fun source(session: Session): LeavingSoonSource? {
		val key = key(session)
		if (!preferences.contains(key + "kind")) return defaultSource
		val kind = preferences.getString(key + "kind", null)?.let { stored ->
			LeavingSoonSource.Kind.entries.find { it.name == stored }
		} ?: return null
		val value = preferences.getString(key + "value", null)?.takeIf { it.isNotBlank() } ?: return null
		if (kind == LeavingSoonSource.Kind.TAG && '|' in value) return null
		if (kind == LeavingSoonSource.Kind.ENHANCED && value != "enhanced") return null
		if (kind == LeavingSoonSource.Kind.COLLECTION && runCatching { java.util.UUID.fromString(value) }.isFailure) return null
		return LeavingSoonSource(kind, value, preferences.getString(key + "name", null) ?: value)
	}

	fun select(session: Session, source: LeavingSoonSource) {
		val key = key(session)
		preferences.edit().putString(key + "kind", source.kind.name)
			.putString(key + "value", source.value).putString(key + "name", source.name)
			.putBoolean(key + "enabled", true).apply()
	}
}
