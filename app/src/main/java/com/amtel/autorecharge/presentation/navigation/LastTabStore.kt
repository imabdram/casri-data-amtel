package com.amtel.autorecharge.presentation.navigation

import android.content.Context

/** Remembers the last top-level tab so reopening the app lands where the operator left off. */
internal object LastTabStore {
    private const val PREFERENCES = "casri_navigation"
    private const val KEY_LAST_TAB = "last_top_level_tab"

    fun read(context: Context): String? =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getString(KEY_LAST_TAB, null)

    fun write(context: Context, route: String) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_TAB, route)
            .apply()
    }
}
