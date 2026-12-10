package org.jellyfin.androidtv.ui.home

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpMethod
import org.jellyfin.sdk.api.client.RawResponse
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult

/** Read the user-filtered queue through Jellyfin, never the removal tool's admin API. */
object EnhancedLeavingSoon {
	const val PATH = "/JellyfinEnhanced/leaving-soon/items"
	private const val MAX_ITEMS = 500
	private const val MAX_BYTES = 8 * 1024 * 1024
	private val json = Json { ignoreUnknownKeys = true }

	suspend fun read(api: ApiClient): BaseItemDtoQueryResult {
		val response = api.request(HttpMethod.GET, PATH, queryParameters = mapOf("limit" to MAX_ITEMS + 1))
		require(response.status == 200)
		return RawResponse(project(response.body), response.status, response.headers).createContent()
	}

	/** The plugin's full DTO can contain newer stream enums; Home only needs browsing fields. */
	internal fun project(body: ByteArray): ByteArray {
		require(body.size <= MAX_BYTES)
		val root = json.parseToJsonElement(body.decodeToString()) as? JsonObject ?: error("Invalid queue response")
		val items = root["Items"] as? JsonArray ?: error("Missing queue items")
		require(items.size <= MAX_ITEMS)
		val projected = items.map { element ->
			val item = element as? JsonObject ?: error("Invalid queue item")
			require(item["Id"] is JsonPrimitive && item["Id"]!!.jsonPrimitive.isString)
			require(item["Type"]?.jsonPrimitive?.content in setOf("Movie", "Series"))
			JsonObject(item.filterKeys { it in BROWSE_FIELDS })
		}
		return JsonObject(mapOf("Items" to JsonArray(projected), "TotalRecordCount" to JsonPrimitive(projected.size), "StartIndex" to JsonPrimitive(0)))
			.toString().encodeToByteArray()
	}

	private val BROWSE_FIELDS = setOf(
		"Id", "Name", "Type", "ServerId", "Overview", "SortName", "PremiereDate", "ProductionYear",
		"CommunityRating", "CriticRating", "OfficialRating", "RunTimeTicks", "IsFolder", "UserData",
		"ImageTags", "BackdropImageTags", "ParentBackdropItemId", "ParentBackdropImageTags", "PrimaryImageAspectRatio",
		"ChildCount", "RecursiveItemCount", "SeriesName", "SeriesId", "ParentLogoItemId", "ParentLogoImageTag",
		"ParentPrimaryImageTag", "ParentThumbItemId", "ParentThumbImageTag", "MediaType", "DisplayPreferencesId",
	)
}
