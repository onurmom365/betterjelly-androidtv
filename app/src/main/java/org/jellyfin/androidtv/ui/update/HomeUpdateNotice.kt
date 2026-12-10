package org.jellyfin.androidtv.ui.update

import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button

internal fun cachedHomeUpdate(preferences: SharedPreferences, installed: Int, sdk: Int): String? {
	val version = preferences.getString("availableVersion", null) ?: return null
	if (!Regex("\\d{1,2}\\.\\d{1,2}\\.\\d{1,2}").matches(version)) return null
	return version.takeIf {
		updateNoticeEligible(preferences.getBoolean("automatic", true), true,
			preferences.getInt("availableCode", 0), installed, preferences.getInt("availableMinSdk", 0), sdk)
	}
}

/** Visible only on Home, with no dialog, focus request, timer dismissal or automatic download. */
@Composable
internal fun HomeUpdateNotice() {
	val context = LocalContext.current
	val owner = LocalLifecycleOwner.current
	val preferences = remember(context) { context.applicationContext.getSharedPreferences("fork-updates", 0) }
	val versions = remember(preferences, owner) {
		callbackFlow {
			fun emitCurrent() { trySend(cachedHomeUpdate(preferences, BuildConfig.VERSION_CODE, Build.VERSION.SDK_INT)) }
			val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
				if (key in setOf("lastSuccessfulCheck", "availableVersion", "availableCode", "availableMinSdk", "automatic")) emitCurrent()
			}
			preferences.registerOnSharedPreferenceChangeListener(listener)
			emitCurrent()
			awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
		}.flowWithLifecycle(owner.lifecycle, Lifecycle.State.RESUMED)
	}
	val version by versions.collectAsState(initial = null)
	if (version != null) {
		Row(
			modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 4.dp)
				.background(JellyfinTheme.colorScheme.button.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
				.padding(horizontal = 12.dp, vertical = 4.dp),
			horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
		) {
			Text(stringResource(R.string.fork_home_update_available, version!!), modifier = Modifier.weight(1f))
			Button(onClick = { context.startActivity(Intent(context, UpdateActivity::class.java)) }) {
				Text(stringResource(R.string.fork_home_review_update))
			}
		}
	}
}

internal fun cacheAvailableUpdate(preferences: SharedPreferences, release: ForkRelease, now: Long) {
	preferences.edit().putString("availableVersion", release.version).putInt("availableCode", release.code)
		.putInt("availableMinSdk", release.minSdk).putLong("lastSuccessfulCheck", now).apply()
}
