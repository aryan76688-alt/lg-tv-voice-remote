package com.lgtv.remote.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class TvPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("lg_tv_remote_prefs", Context.MODE_PRIVATE)

    fun getSavedTvs(): List<SavedTv> {
        val raw = prefs.getString(KEY_SAVED_TVS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        SavedTv(
                            id = obj.optString("id", obj.optString("ip")),
                            name = obj.optString("name", "LG Smart TV"),
                            ip = obj.optString("ip"),
                            mac = obj.optString("mac", ""),
                            clientKey = obj.optString("clientKey", ""),
                            useSsl = obj.optBoolean("useSsl", false),
                            lastConnectedMs = obj.optLong("lastConnectedMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.lastConnectedMs }
        }.getOrDefault(emptyList())
    }

    fun upsertTv(tv: SavedTv) {
        val current = getSavedTvs().toMutableList()
        val index = current.indexOfFirst { it.ip == tv.ip || it.id == tv.id }
        if (index >= 0) {
            val existing = current[index]
            current[index] = tv.copy(
                mac = tv.mac.ifBlank { existing.mac },
                clientKey = tv.clientKey.ifBlank { existing.clientKey },
                name = tv.name.ifBlank { existing.name }
            )
        } else {
            current.add(tv)
        }
        saveList(current)
        setActiveTvIp(tv.ip)
    }

    fun removeTv(ip: String) {
        val filtered = getSavedTvs().filterNot { it.ip == ip }
        saveList(filtered)
        if (getActiveTvIp() == ip) {
            setActiveTvIp(filtered.firstOrNull()?.ip ?: "")
        }
    }

    fun getActiveTvIp(): String = prefs.getString(KEY_ACTIVE_IP, "") ?: ""

    fun setActiveTvIp(ip: String) {
        prefs.edit().putString(KEY_ACTIVE_IP, ip).apply()
    }

    private fun saveList(list: List<SavedTv>) {
        val array = JSONArray()
        list.forEach { tv ->
            array.put(
                JSONObject().apply {
                    put("id", tv.id)
                    put("name", tv.name)
                    put("ip", tv.ip)
                    put("mac", tv.mac)
                    put("clientKey", tv.clientKey)
                    put("useSsl", tv.useSsl)
                    put("lastConnectedMs", tv.lastConnectedMs)
                }
            )
        }
        prefs.edit().putString(KEY_SAVED_TVS, array.toString()).apply()
    }

    companion object {
        private const val KEY_SAVED_TVS = "saved_tvs"
        private const val KEY_ACTIVE_IP = "active_tv_ip"
    }
}
