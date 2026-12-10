package org.jellyfin.androidtv.ui.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import java.util.UUID

class LeavingSoonTagDiscoveryTests : FunSpec({
	val user = UUID.randomUUID()
	val movies = UUID.randomUUID()
	val shows = UUID.randomUUID()
	test("nonempty root avoids additional library queries") {
		val discovery = LeavingSoonTagDiscovery(
			libraryIds = { error("Should not query libraries") },
			tags = { id, parent -> id shouldBe user; parent shouldBe null; listOf("rotate") },
		)
		discovery.discover(user) shouldBe listOf("rotate")
	}
	test("empty root discovers tags in each accessible library with the same user scope") {
		val calls = mutableListOf<UUID?>()
		val discovery = LeavingSoonTagDiscovery(
			libraryIds = { id -> id shouldBe user; listOf(movies, shows, movies) },
			tags = { id, parent ->
				id shouldBe user
				calls += parent
				when (parent) {
					movies -> listOf("space", "JE Arr Tag: rotate")
					shows -> listOf("SPACE", "animation")
					else -> emptyList()
				}
			},
		)
		discovery.discover(user) shouldBe listOf("space", "JE Arr Tag: rotate", "animation")
		calls shouldBe listOf(null, movies, shows)
	}
	test("no accessible libraries does not broaden the query") {
		var calls = 0
		val discovery = LeavingSoonTagDiscovery(libraryIds = { emptyList() }, tags = { _, parent ->
			parent shouldBe null; calls++; emptyList()
		})
		discovery.discover(user) shouldBe emptyList()
		calls shouldBe 1
	}
	test("unsafe labels do not prevent scoped fallback or become broad tag filters") {
		val discovery = LeavingSoonTagDiscovery(libraryIds = { listOf(movies) }, tags = { _, parent ->
			if (parent == null) listOf("", "rotate|favorites") else listOf(" ", "rotate", "ROTATE")
		})
		discovery.discover(user) shouldBe listOf("rotate")
	}
	test("a failed library lookup is an error rather than a misleading partial or empty list") {
		val failure = IllegalStateException("test fixture")
		val discovery = LeavingSoonTagDiscovery(libraryIds = { listOf(movies, shows) }, tags = { _, parent ->
			when (parent) { movies -> listOf("rotate"); shows -> throw failure; else -> emptyList() }
		})
		runCatching { discovery.discover(user) }.exceptionOrNull() shouldBe failure
	}
	test("cancellation is not converted into missing metadata or retried") {
		var libraryCalls = 0
		val cancelled = CancellationException("test fixture")
		val discovery = LeavingSoonTagDiscovery(libraryIds = { libraryCalls++; emptyList() }, tags = { _, _ -> throw cancelled })
		runCatching { discovery.discover(user) }.exceptionOrNull() shouldBe cancelled
		libraryCalls shouldBe 0
	}
})
