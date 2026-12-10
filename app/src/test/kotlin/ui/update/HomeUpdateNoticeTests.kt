package org.jellyfin.androidtv.ui.update

import android.content.SharedPreferences
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk

class HomeUpdateNoticeTests : FunSpec({
	fun preferences(values: MutableMap<String, Any>): SharedPreferences {
		val editor = mockk<SharedPreferences.Editor>(relaxed = true)
		every { editor.putString(any(), any()) } answers { values[firstArg()] = secondArg<String>(); editor }
		every { editor.putInt(any(), any()) } answers { values[firstArg()] = secondArg<Int>(); editor }
		every { editor.putLong(any(), any()) } answers { values[firstArg()] = secondArg<Long>(); editor }
		return mockk<SharedPreferences> {
			every { edit() } returns editor
			every { getBoolean(any(), any()) } answers { values[firstArg()] as? Boolean ?: secondArg<Boolean>() }
			every { getInt(any(), any()) } answers { values[firstArg()] as? Int ?: secondArg<Int>() }
			every { getString(any(), any()) } answers { values[firstArg()] as? String ?: secondArg<String?>() }
		}
	}
	fun available() = mutableMapOf<String, Any>("availableVersion" to "1.0.6", "availableCode" to 1000699, "availableMinSdk" to 21)
	test("a compatible newer update stays visible across repeated reads despite legacy popup acknowledgement") {
		val values = available().apply { put("shownCode", 1000699) }
		val prefs = preferences(values)
		repeat(3) { cachedHomeUpdate(prefs, 1000599, 30) shouldBe "1.0.6" }
		cachedHomeUpdate(prefs, 1000699, 30) shouldBe null
	}
	test("automatic off, incompatible, older and malformed versions have no banner") {
		for ((key, value) in listOf("automatic" to false, "availableMinSdk" to 31,
			"availableCode" to 1000499, "availableVersion" to "bad text", "availableVersion" to "1.0.6-rc.1")) {
			val values = available().apply { put(key, value) }
			cachedHomeUpdate(preferences(values), 1000599, 30) shouldBe null
		}
		cachedHomeUpdate(preferences(mutableMapOf()), 1000599, 30) shouldBe null
	}
	test("successful automatic and manual checks share the cache and a new installed version clears eligibility") {
		val values = mutableMapOf<String, Any>()
		val prefs = preferences(values)
		val release = ForkRelease("1.0.6", 1000699, 21, UpdateAsset("fixture", "unused", 1, "fixture"), "fixture")
		cacheAvailableUpdate(prefs, release, 1234)
		values["lastSuccessfulCheck"] shouldBe 1234L
		cachedHomeUpdate(prefs, 1000599, 30) shouldBe "1.0.6"
		cacheAvailableUpdate(prefs, release.copy(version = "1.0.5", code = 1000599), 2345)
		cachedHomeUpdate(prefs, 1000599, 30) shouldBe null
	}
})
