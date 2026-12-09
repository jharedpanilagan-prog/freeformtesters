package dev.freeform.launcher

import android.content.Context

object FavoritesStore {
    private const val PREFS = "freeform_favorites"
    private const val KEY = "packages"

    fun packages(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY, emptySet())?.toSet() ?: emptySet()

    fun contains(context: Context, packageName: String): Boolean = packages(context).contains(packageName)

    fun toggle(context: Context, packageName: String) {
        val updated = packages(context).toMutableSet()
        if (!updated.add(packageName)) updated.remove(packageName)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY, updated).apply()
    }

    fun remove(context: Context, packageName: String) {
        val updated = packages(context).toMutableSet()
        updated.remove(packageName)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY, updated).apply()
    }
}
