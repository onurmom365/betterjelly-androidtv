package org.jellyfin.androidtv.ui.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

class EnhancedLeavingSoonTests : FunSpec({
	val movie = """{"Id":"11111111111111111111111111111111","Type":"Movie","Name":"Fixture Movie","ImageTags":{"Primary":"poster-fixture"},"UserData":{"PlaybackPositionTicks":90000000,"Played":false,"PlayCount":0,"IsFavorite":false,"Key":"fixture","ItemId":"11111111111111111111111111111111"},"MediaStreams":[{"VideoRangeType":"NEW_ENUM_NOT_IN_SDK"}],"MediaSources":[{"Path":"not-for-home"}]}"""
	val series = """{"Id":"22222222222222222222222222222222","Type":"Series","Name":"Fixture Series"}"""
	fun response(items: String) = """{"Items":[$items],"TotalRecordCount":2}""".encodeToByteArray()

	test("fixed authenticated SDK GET requests only the user feed, never admin or removal routes") {
		val api = mockk<ApiClient>()
		coEvery { api.request(any(), any(), any(), any(), any()) } returns RawResponse(response(movie), 200, emptyMap())
		val result = EnhancedLeavingSoon.read(api)
		result.items.single().name shouldBe "Fixture Movie"
		coVerify(exactly = 1) { api.request(HttpMethod.GET, EnhancedLeavingSoon.PATH, emptyMap(), mapOf("limit" to 501), null) }
	}
	test("projection decodes real Jellyfin DTOs and preserves poster, user data and queue order") {
		val projected = EnhancedLeavingSoon.project(response("$series,$movie"))
		val result = RawResponse(projected, 200, emptyMap()).createContent<BaseItemDtoQueryResult>()
		result.items.map { it.type } shouldBe listOf(BaseItemKind.SERIES, BaseItemKind.MOVIE)
		result.items[1].imageTags?.get(org.jellyfin.sdk.model.api.ImageType.PRIMARY) shouldBe "poster-fixture"
		result.items[1].userData?.playbackPositionTicks shouldBe 90000000L
		result.items[1].mediaStreams shouldBe null
		result.items[1].mediaSources shouldBe null
		result.totalRecordCount shouldBe 2
	}
	test("new stream enum values and full source paths are excluded before SDK decode") {
		val projected = Json.parseToJsonElement(EnhancedLeavingSoon.project(response(movie)).decodeToString()).jsonObject
		val item = projected.getValue("Items").jsonArray.single().jsonObject
		item.containsKey("MediaStreams") shouldBe false
		item.containsKey("MediaSources") shouldBe false
	}
	test("valid empty queue stays empty; arbitrary JSON and unsupported types are not treated as queues") {
		val empty = RawResponse(EnhancedLeavingSoon.project(response("")), 200, emptyMap()).createContent<BaseItemDtoQueryResult>()
		empty.items shouldBe emptyList()
		empty.totalRecordCount shouldBe 0
		for (body in listOf("{}", "{\"Items\":null}", "{\"Items\":[{}]}", "{\"Items\":[{\"Id\":\"x\",\"Type\":\"Episode\"}]}")) {
			runCatching { EnhancedLeavingSoon.project(body.encodeToByteArray()) }.isFailure shouldBe true
		}
	}
	test("oversized queues are rejected rather than silently truncated") {
		val many = (1..501).joinToString(",") { series }
		runCatching { EnhancedLeavingSoon.project(response(many)) }.isFailure shouldBe true
		runCatching { EnhancedLeavingSoon.project(ByteArray(8 * 1024 * 1024 + 1)) }.isFailure shouldBe true
	}
	test("plugin-source configuration can never fall through to an unfiltered standard Items query") {
		runCatching { LeavingSoonSource(LeavingSoonSource.Kind.ENHANCED, "enhanced", "Feed").query(UUID.randomUUID()) }.isFailure shouldBe true
	}
	test("non-success responses do not become an empty successful preview") {
		val api = mockk<ApiClient>()
		coEvery { api.request(any(), any(), any(), any(), any()) } returns RawResponse(response(""), 404, emptyMap())
		runCatching { EnhancedLeavingSoon.read(api) }.isFailure shouldBe true
	}
})
