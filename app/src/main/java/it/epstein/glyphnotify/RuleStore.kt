package it.epstein.glyphnotify

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Rule(
    val pkg: String,      // package esatto, "" = qualsiasi
    val keyword: String,  // sottostringa su titolo+testo, "" = qualsiasi
    val zone: Int         // 0..4
) {
    fun matches(p: String, title: String, text: String): Boolean {
        if (pkg.isNotEmpty() && pkg != p) return false
        if (keyword.isNotEmpty()) {
            val hay = (title + " " + text).lowercase()
            if (!hay.contains(keyword.lowercase())) return false
        }
        return true
    }
}

object RuleStore {
    private const val PREFS = "rules"
    private const val KEY = "rules_json"

    fun load(context: Context): MutableList<Rule> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY, null) ?: return mutableListOf()
        val out = mutableListOf<Rule>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Rule(
                        o.optString("pkg", ""),
                        o.optString("keyword", ""),
                        o.getInt("zone")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun save(context: Context, rules: List<Rule>) {
        val arr = JSONArray()
        for (r in rules) {
            arr.put(
                JSONObject()
                    .put("pkg", r.pkg)
                    .put("keyword", r.keyword)
                    .put("zone", r.zone)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }
}
