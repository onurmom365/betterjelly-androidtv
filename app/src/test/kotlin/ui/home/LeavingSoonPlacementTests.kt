package org.jellyfin.androidtv.ui.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class LeavingSoonPlacementTests : FunSpec({
	test("Continue Watching takes priority over library and recently added rows") {
		leavingSoonInsertionIndex(listOf("notice", "library", "resume", "next", "latest"), "resume", "library", listOf("notice")) shouldBe 3
	}
	test("an asynchronously removed empty Continue Watching row falls back to My Media") {
		leavingSoonInsertionIndex(listOf("library", "next", "latest"), "resume", "library", emptyList()) shouldBe 1
	}
	test("without either anchor the row is prominent but follows special notices and now playing") {
		leavingSoonInsertionIndex(listOf("notice", "playing", "latest"), "resume", "library", listOf("notice", "playing")) shouldBe 2
		leavingSoonInsertionIndex(listOf("latest"), null, null, emptyList()) shouldBe 0
		leavingSoonInsertionIndex(emptyList<String>(), null, null, emptyList()) shouldBe 0
	}
})
