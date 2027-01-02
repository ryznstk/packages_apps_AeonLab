/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import org.json.JSONObject

/** Reads and writes many settings at once, and keeps them as JSON. Null means not set. */
object SettingValues {

    class WriteResult(val written: Int, val failed: Int)

    fun read(store: SettingStore, keys: Collection<SettingKey>): Map<SettingKey, String?> =
        keys.associateWith { store[it] }

    /** Writes [values] in their order. */
    fun write(store: SettingStore, values: Map<SettingKey, String?>): WriteResult {
        val written = values.count { (key, value) -> store.put(key, value) }
        return WriteResult(written, values.size - written)
    }

    /** One object for each table that has a value. */
    fun toJson(values: Map<SettingKey, String?>): JSONObject {
        val json = JSONObject()
        for ((table, ofTable) in values.entries.groupBy { it.key.table }) {
            val names = JSONObject()
            for ((key, value) in ofTable) names.put(key.name, value ?: JSONObject.NULL)
            json.put(table.id, names)
        }
        return json
    }

    /** What [json] has of the [allowed] settings. Anything else in it is left out. */
    fun fromJson(json: JSONObject, allowed: Set<SettingKey>): Map<SettingKey, String?> {
        val values = LinkedHashMap<SettingKey, String?>()
        for (table in SettingTable.entries) {
            val names = json.optJSONObject(table.id) ?: continue
            for (name in names.keys()) {
                val key = SettingKey(table, name)
                if (key in allowed) {
                    values[key] = if (names.isNull(name)) null else names.get(name).toString()
                }
            }
        }
        return values
    }
}
