package com.shohayok.pos.voice

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class RegionalAlias(
    val source: String,
    val target: String,
    val category: String = "GENERAL"
)

/**
 * প্রতিদিন নতুন আঞ্চলিক শব্দ/উচ্চারণ যোগ বা আপডেট করার অফলাইন স্টোর।
 */
class RegionalAliasStore(context: Context) {
    private val sp = context.getSharedPreferences("shohayok_regional_aliases", Context.MODE_PRIVATE)
    private val keyAliases = "aliases_v1"

    fun loadAll(): List<RegionalAlias> {
        val raw = sp.getString(keyAliases, null) ?: return seedDefaults().also { saveAll(it) }
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val src = obj.optString("source").trim()
                val tgt = obj.optString("target").trim()
                if (src.isEmpty() || tgt.isEmpty()) null
                else RegionalAlias(
                    source = src,
                    target = tgt,
                    category = obj.optString("category", "GENERAL")
                )
            }
        } catch (_: Exception) {
            seedDefaults()
        }
    }

    fun saveAll(items: List<RegionalAlias>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("source", item.source.trim())
                    put("target", item.target.trim())
                    put("category", item.category)
                }
            )
        }
        sp.edit().putString(keyAliases, arr.toString()).commit()
    }

    fun upsertAlias(source: String, target: String, category: String = "GENERAL") {
        val s = source.trim().lowercase()
        val t = target.trim().lowercase()
        if (s.isEmpty() || t.isEmpty()) return

        val list = loadAll().toMutableList()
        val idx = list.indexOfFirst { it.source.lowercase() == s }
        val entry = RegionalAlias(s, t, category)
        if (idx >= 0) list[idx] = entry else list.add(entry)
        saveAll(list)
    }

    fun removeAlias(source: String) {
        val s = source.trim().lowercase()
        saveAll(loadAll().filterNot { it.source.lowercase() == s })
    }

    fun asAliasMap(): Map<String, String> =
        loadAll().associate { it.source.lowercase() to it.target.lowercase() }

    private fun seedDefaults(): List<RegionalAlias> = listOf(
        RegionalAlias("উঠকাইতাছি", "উঠছি", "VERB"),
        RegionalAlias("উঠতাছি", "উঠছি", "VERB"),
        RegionalAlias("আঙ্গোরে", "আমাদেরকে", "PRONOUN"),
        RegionalAlias("তুঙ্গারে", "তোমাদেরকে", "PRONOUN"),
        RegionalAlias("আইগগুলু", "এগুলো", "DEMONSTRATIVE"),
        RegionalAlias("এইগগুলু", "এগুলো", "DEMONSTRATIVE"),
        RegionalAlias("চাইল", "চাল", "PRODUCT"),
        RegionalAlias("চাউল", "চাল", "PRODUCT"),
        RegionalAlias("বাইর নিছে", "বাকি নিছে", "CREDIT"),
        RegionalAlias("বাহির নিছে", "বাকি নিছে", "CREDIT"),
        RegionalAlias("দেবা চাইছে", "দিবে বলেছে", "CREDIT")
    )
}