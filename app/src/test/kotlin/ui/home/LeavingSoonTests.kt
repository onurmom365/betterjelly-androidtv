package org.jellyfin.androidtv.ui.home

import android.content.Context
import android.content.SharedPreferences
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.jellyfin.androidtv.auth.repository.Session
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class LeavingSoonTests : FunSpec({
	fun rejects(action: () -> Unit) {
		(runCatching(action).exceptionOrNull() is IllegalArgumentException) shouldBe true
	}
	val user = UUID.randomUUID()
	val collection = UUID.randomUUID()
	test("tag source requests exact Jellyfin membership for current user, including watched titles") {
		val query = LeavingSoonSource(LeavingSoonSource.Kind.TAG, "JE Arr Tag: rotate", "rotate").query(user)
		query.userId shouldBe user
		query.tags shouldBe listOf("JE Arr Tag: rotate")
		query.parentId shouldBe null
		query.recursive shouldBe true
		query.includeItemTypes?.toSet() shouldBe setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)
		query.isPlayed shouldBe null
		query.isFavorite shouldBe null
	}
	test("collection source never falls back to an unfiltered library query") {
		val query = LeavingSoonSource(LeavingSoonSource.Kind.COLLECTION, collection.toString(), "Last Chance").query(user)
		query.parentId shouldBe collection
		query.tags shouldBe null
		query.recursive shouldBe false
		rejects { LeavingSoonSource(LeavingSoonSource.Kind.COLLECTION, "bad-id", "Broken").query(user) }
	}
	test("blank or pipe-delimited tags cannot accidentally mark the whole library or broaden membership") {
		for (tag in listOf("", " ", "rotate|favorites")) {
			rejects { LeavingSoonSource(LeavingSoonSource.Kind.TAG, tag, tag).query(user) }
		}
	}
	test("pagination keeps the same source and user with bounded pages") {
		val source = LeavingSoonSource(LeavingSoonSource.Kind.TAG, "rotate", "rotate")
		val first = source.query(user)
		val next = source.query(user, 40)
		next.copy(startIndex = first.startIndex) shouldBe first
		next.startIndex shouldBe 40
		next.limit shouldBe 40
		rejects { source.query(user, -1) }
		rejects { source.query(user, limit = 0) }
		rejects { source.query(user, limit = 101) }
	}
	test("suggestions use exact conventional labels rather than arbitrary substring guesses") {
		LeavingSoonSource.isSuggested(" JE Arr Tag: rotate ") shouldBe true
		LeavingSoonSource.isSuggested("Last Chance") shouldBe true
		LeavingSoonSource.isSuggested("Do not rotate") shouldBe false
		LeavingSoonSource.isSuggested("rotated-out archive") shouldBe false
	}

	fun storage(): Pair<LeavingSoonSettings, MutableMap<String, Any>> {
		val values = mutableMapOf<String, Any>()
		val editor = mockk<SharedPreferences.Editor>(relaxed = true)
		every { editor.putString(any(), any()) } answers { secondArg<String?>()?.let { values[firstArg()] = it }; editor }
		every { editor.putBoolean(any(), any()) } answers { values[firstArg()] = secondArg<Boolean>(); editor }
		val prefs = mockk<SharedPreferences>()
		every { prefs.edit() } returns editor
		every { prefs.contains(any()) } answers { values.containsKey(firstArg<String>()) }
		every { prefs.getString(any(), any()) } answers { values[firstArg()] as? String ?: secondArg<String?>() }
		every { prefs.getBoolean(any(), any()) } answers { values[firstArg()] as? Boolean ?: secondArg<Boolean>() }
		val context = mockk<Context>()
		every { context.getSharedPreferences("leaving_soon", Context.MODE_PRIVATE) } returns prefs
		every { context.getString(org.jellyfin.androidtv.R.string.leaving_soon_enhanced) } returns "Enhanced queue"
		return LeavingSoonSettings(context) to values
	}
	test("selection and visibility are local to each server and account") {
		val (settings, values) = storage()
		val a = Session(user, UUID.randomUUID(), "never-stored-token")
		val b = a.copy(userId = UUID.randomUUID())
		val c = a.copy(serverId = UUID.randomUUID())
		settings.enabled(a) shouldBe true
		settings.source(a)?.kind shouldBe LeavingSoonSource.Kind.ENHANCED
		val source = LeavingSoonSource(LeavingSoonSource.Kind.TAG, "rotate", "rotate")
		settings.select(a, source)
		settings.source(a) shouldBe source
		settings.enabled(a) shouldBe true
		for (other in listOf(b, c)) {
			settings.source(other)?.kind shouldBe LeavingSoonSource.Kind.ENHANCED
			settings.enabled(other) shouldBe true
		}
		settings.setEnabled(a, false)
		settings.source(a) shouldBe source
		settings.enabled(a) shouldBe false
		values.values.contains(a.accessToken) shouldBe false
	}
	test("fresh accounts default to Enhanced without writing over any explicit source or off choice") {
		val (settings, values) = storage()
		val session = Session(user, UUID.randomUUID(), "unused")
		settings.enabled(session) shouldBe true
		settings.source(session)?.value shouldBe "enhanced"
		values.isEmpty() shouldBe true
		val custom = LeavingSoonSource(LeavingSoonSource.Kind.COLLECTION, collection.toString(), "Custom")
		settings.select(session, custom)
		settings.setEnabled(session, false)
		settings.source(session) shouldBe custom
		settings.enabled(session) shouldBe false
	}
	test("invalid saved sources fail closed instead of requesting every movie") {
		val (settings, values) = storage()
		val session = Session(user, UUID.randomUUID(), "unused")
		settings.select(session, LeavingSoonSource(LeavingSoonSource.Kind.COLLECTION, collection.toString(), "Last Chance"))
		val key = "${session.serverId}/${session.userId}/"
		values[key + "value"] = "invalid"
		settings.source(session) shouldBe null
		values[key + "kind"] = "unknown"
		settings.source(session) shouldBe null
		values[key + "kind"] = "TAG"
		values[key + "value"] = "rotate|other"
		settings.source(session) shouldBe null
	}
})
