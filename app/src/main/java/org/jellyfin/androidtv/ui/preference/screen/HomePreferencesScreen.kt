package org.jellyfin.androidtv.ui.preference.screen

import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.auth.repository.SessionRepository
import org.jellyfin.androidtv.constant.HomeSectionType
import org.jellyfin.androidtv.preference.UserSettingPreferences
import org.jellyfin.androidtv.ui.home.LeavingSoonSettings
import org.jellyfin.androidtv.ui.home.LeavingSoonSourcePicker
import org.jellyfin.androidtv.ui.preference.dsl.OptionsFragment
import org.jellyfin.androidtv.ui.preference.dsl.action
import org.jellyfin.androidtv.ui.preference.dsl.checkbox
import org.jellyfin.androidtv.ui.preference.dsl.enum
import org.jellyfin.androidtv.ui.preference.dsl.info
import org.jellyfin.androidtv.ui.preference.dsl.optionsScreen
import org.jellyfin.preference.store.PreferenceStore
import org.jellyfin.sdk.api.client.ApiClient
import org.koin.android.ext.android.inject

class HomePreferencesScreen : OptionsFragment() {
	private val userSettingPreferences: UserSettingPreferences by inject()
	private val api: ApiClient by inject()
	private val sessions: SessionRepository by inject()
	private val leavingSoon by lazy { LeavingSoonSettings(requireContext()) }
	private val sourcePicker by lazy { LeavingSoonSourcePicker(this, api, sessions, ::rebuild) }

	override val stores: Array<PreferenceStore<*, *>>
		get() = arrayOf(userSettingPreferences)

	override val screen by optionsScreen {
		setTitle(R.string.home_prefs)

		category {
			setTitle(R.string.leaving_soon)
			checkbox {
				setTitle(R.string.leaving_soon_show)
				setContent(R.string.leaving_soon_show_description)
				bind {
					get { sessions.currentSession.value?.let(leavingSoon::enabled) ?: false }
					set { enabled -> sessions.currentSession.value?.let { leavingSoon.setEnabled(it, enabled) } }
					default { false }
				}
			}
			action {
				setTitle(R.string.leaving_soon_source)
				content = sessions.currentSession.value?.let(leavingSoon::source)?.name ?: getString(R.string.leaving_soon_not_configured)
				onActivate = sourcePicker::show
			}
			info { setContent(R.string.leaving_soon_source_help) }
		}

		category {
			setTitle(R.string.home_sections)

			userSettingPreferences.homesections.forEachIndexed { index, section ->
				enum<HomeSectionType> {
					title = getString(R.string.home_section_i, index + 1)
					bind(userSettingPreferences, section)
				}
			}
		}
	}

	override fun onDestroyView() {
		sourcePicker.close()
		super.onDestroyView()
	}
}
