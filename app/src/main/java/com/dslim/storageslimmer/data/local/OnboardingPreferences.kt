package com.dslim.storageslimmer.data.local

import android.content.Context

/**
 * Menyimpan status onboarding pertama kali (offline, ringan via SharedPreferences):
 * 1. Disclaimer slides -> wajib disetujui sebelum izin aplikasi diminta.
 * 2. Tutorial slides -> dapat di-skip kapan saja.
 */
class OnboardingPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    var disclaimerAccepted: Boolean
        get() = prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false)
        set(value) = prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, value).apply()

    var tutorialCompleted: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_TUTORIAL_COMPLETED, value).apply()

    companion object {
        private const val PREF_NAME = "storage_slimmer_onboarding"
        private const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted"
        private const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"
    }
}
