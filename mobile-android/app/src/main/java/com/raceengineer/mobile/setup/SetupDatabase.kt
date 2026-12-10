package com.raceengineer.mobile.setup

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Local offline F1 25 Setup Database loaded from bundled assets/setups_f125.json.
 * Works 100% without internet connection during sessions.
 */
class SetupDatabase(private val entries: List<F1SetupEntry>) {

    fun getAll(): List<F1SetupEntry> = entries

    fun getAvailableTracks(): List<Pair<Int, String>> =
        entries.map { it.trackId to it.trackName }.distinctBy { it.first }.sortedBy { it.second }

    companion object {
        fun loadFromAssets(context: Context): SetupDatabase {
            return try {
                val json = context.assets.open("setups_f125.json").bufferedReader().use { it.readText() }
                val type = object : TypeToken<List<F1SetupEntry>>() {}.type
                val list: List<F1SetupEntry> = Gson().fromJson(json, type) ?: emptyList()
                SetupDatabase(list)
            } catch (_: Exception) {
                SetupDatabase(emptyList())
            }
        }
    }
}
