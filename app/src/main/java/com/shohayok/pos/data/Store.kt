package com.shohayok.pos.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** SharedPreferences-এ ছোট JSON সেভ (অফলাইন) */
class Store(context: Context) {
    private val sp = context.getSharedPreferences("sohoj_khata", Context.MODE_PRIVATE)

    fun <T> load(key: String, parse: (JSONObject) -> T): List<T>? {
        val s = sp.getString(key, null) ?: return null
        return try {
            val arr = JSONArray(s)
            (0 until arr.length()).map { parse(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            null
        }
    }

    fun <T> save(key: String, items: List<T>, toJson: (T) -> JSONObject) {
        val arr = JSONArray()
        items.forEach { arr.put(toJson(it)) }
        sp.edit().putString(key, arr.toString()).apply()
    }

    fun getString(key: String, default: String): String = sp.getString(key, default) ?: default
    fun putString(key: String, v: String) { sp.edit().putString(key, v).apply() }
    fun getInt(key: String, default: Int): Int = sp.getInt(key, default)
    fun putInt(key: String, v: Int) { sp.edit().putInt(key, v).apply() }

    // ---- নতুন: floating bar position persist ----
    fun getFloat(key: String, default: Float): Float = sp.getFloat(key, default)
    fun putFloat(key: String, v: Float) { sp.edit().putFloat(key, v).apply() }
}