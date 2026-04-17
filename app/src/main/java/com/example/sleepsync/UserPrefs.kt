package com.example.sleepsync
import android.content.Context

object UserPrefs {

    private const val PREFS = "SleepSyncPrefs"
    private const val KEY_NAME = "baby_name"

    fun saveName(context: Context, name: String) {
        context.getSharedPreferences(PREFS, 0)
            .edit()
            .putString(KEY_NAME, name)
            .apply()
    }

    fun getName(context: Context): String {
        return context.getSharedPreferences(PREFS, 0)
            .getString(KEY_NAME, "Baby") ?: "Baby"
    }
}