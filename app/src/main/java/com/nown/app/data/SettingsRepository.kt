package com.nown.app.data

class SettingsRepository(
    private val dataSource: PreferencesDataSource,
) {
    fun selectedPackages(): Set<String> = dataSource.stringSet(PreferenceKeys.SELECTED_PACKAGES)

    fun setSelectedPackages(packages: Set<String>) {
        dataSource.putStringSet(PreferenceKeys.SELECTED_PACKAGES, packages)
    }

    fun defaultDurationMinutes(): Int = dataSource.int(PreferenceKeys.DEFAULT_DURATION_MINUTES, 60)

    fun setDefaultDurationMinutes(minutes: Int) {
        dataSource.putInt(PreferenceKeys.DEFAULT_DURATION_MINUTES, minutes.coerceIn(1, MAX_MINUTES))
    }

    fun onboardingCompleted(): Boolean = dataSource.boolean(PreferenceKeys.ONBOARDING_COMPLETED)

    fun setOnboardingCompleted(completed: Boolean) {
        dataSource.putBoolean(PreferenceKeys.ONBOARDING_COMPLETED, completed)
    }

    fun hyperOsAutostartConfirmed(): Boolean =
        dataSource.boolean(PreferenceKeys.HYPEROS_AUTOSTART_CONFIRMED)

    fun setHyperOsAutostartConfirmed(confirmed: Boolean) {
        dataSource.putBoolean(PreferenceKeys.HYPEROS_AUTOSTART_CONFIRMED, confirmed)
    }

    companion object {
        const val MAX_MINUTES = 7 * 24 * 60
    }
}
