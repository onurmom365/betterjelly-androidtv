package org.jellyfin.androidtv.ui.home

/** Resolve against visible rows: asynchronous empty-row removal must not bury Leaving Soon. */
internal fun <T> leavingSoonInsertionIndex(visible: List<T>, resume: T?, library: T?, leading: List<T>): Int {
	for (anchor in listOfNotNull(resume, library)) {
		val index = visible.indexOf(anchor)
		if (index >= 0) return index + 1
	}
	return (visible.indexOfLast { it in leading } + 1).coerceAtLeast(0)
}
