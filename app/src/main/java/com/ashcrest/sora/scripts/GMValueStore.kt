package com.ashcrest.sora.scripts

import android.content.Context
import org.json.JSONObject

class SharedPreferencesGMValueStore(context: Context) : GMValueStore {

    private val preferences = context.getSharedPreferences("sora_gm_values", Context.MODE_PRIVATE)

    override fun get(scriptId: Long, key: String): String? =
        preferences.getString(fullKey(scriptId, key), null)

    override fun set(scriptId: Long, key: String, value: String) {
        preferences.edit().putString(fullKey(scriptId, key), value).apply()
    }

    override fun delete(scriptId: Long, key: String) {
        preferences.edit().remove(fullKey(scriptId, key)).apply()
    }

    override fun list(scriptId: Long): Map<String, String> {
        val prefix = prefix(scriptId)
        val result = linkedMapOf<String, String>()
        preferences.all.forEach { (key, value) ->
            if (key.startsWith(prefix) && value is String) {
                result[key.removePrefix(prefix)] = value
            }
        }
        return result
    }

    fun export(scriptId: Long): String {
        val json = JSONObject()
        list(scriptId).forEach { (key, value) -> json.put(key, value) }
        return json.toString()
    }

    private fun prefix(scriptId: Long): String = "script:$scriptId:"

    private fun fullKey(scriptId: Long, key: String): String = prefix(scriptId) + key
}
