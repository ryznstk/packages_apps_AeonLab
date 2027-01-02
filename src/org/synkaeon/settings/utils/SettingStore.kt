/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.os.Bundle
import android.os.SystemProperties
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import lineageos.providers.LineageSettings

/** Where an option of Aeon Lab is stored. The [id] is its name in a backup file. */
enum class SettingTable(val id: String) {
    SYSTEM("system"),
    SECURE("secure"),
    GLOBAL("global"),
    LINEAGE_SYSTEM("lineage_system"),
    LINEAGE_SECURE("lineage_secure"),
    PROPERTY("sysprop");

    /** Whether all users of the phone have the same value. */
    val isShared: Boolean
        get() = this == GLOBAL || this == PROPERTY

    companion object {
        /** The table that the preference with the XML tag [tag] writes to, if its name tells. */
        fun ofTag(tag: String): SettingTable? =
            when {
                "LineageSecureSetting" in tag -> LINEAGE_SECURE
                "LineageSystemSetting" in tag -> LINEAGE_SYSTEM
                "GlobalSetting" in tag -> GLOBAL
                "SecureSetting" in tag -> SECURE
                "SystemSetting" in tag -> SYSTEM
                "SystemProperty" in tag -> PROPERTY
                else -> null
            }
    }
}

data class SettingKey(val table: SettingTable, val name: String) {
    override fun toString() = "${table.id}:$name"

    companion object {
        fun system(name: String) = SettingKey(SettingTable.SYSTEM, name)

        fun secure(name: String) = SettingKey(SettingTable.SECURE, name)
    }
}

/** Reads and writes options. A value of null means that the option is not set. */
interface SettingStore {
    operator fun get(key: SettingKey): String?

    /** Returns whether the value was stored. */
    fun put(key: SettingKey, value: String?): Boolean
}

/** The settings of the current user. */
class DeviceSettingStore(context: Context) : SettingStore {
    private val resolver = context.applicationContext.contentResolver

    override fun get(key: SettingKey): String? =
        try {
            val user = UserHandle.USER_CURRENT
            when (key.table) {
                SettingTable.SYSTEM -> Settings.System.getStringForUser(resolver, key.name, user)
                SettingTable.SECURE -> Settings.Secure.getStringForUser(resolver, key.name, user)
                SettingTable.GLOBAL -> Settings.Global.getString(resolver, key.name)
                SettingTable.LINEAGE_SYSTEM ->
                    LineageSettings.System.getStringForUser(resolver, key.name, user)
                SettingTable.LINEAGE_SECURE ->
                    LineageSettings.Secure.getStringForUser(resolver, key.name, user)
                SettingTable.PROPERTY -> SystemProperties.get(key.name, "").ifEmpty { null }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read $key", e)
            null
        }

    override fun put(key: SettingKey, value: String?): Boolean =
        try {
            val user = UserHandle.USER_CURRENT
            when (key.table) {
                SettingTable.SYSTEM ->
                    Settings.System.putStringForUser(resolver, key.name, value, user)
                SettingTable.SECURE ->
                    Settings.Secure.putStringForUser(resolver, key.name, value, user)
                SettingTable.GLOBAL -> Settings.Global.putString(resolver, key.name, value)
                SettingTable.LINEAGE_SYSTEM ->
                    if (value != null) {
                        LineageSettings.System.putStringForUser(resolver, key.name, value, user)
                    } else {
                        deleteLineage(LineageSettings.CALL_METHOD_DELETE_SYSTEM, key.name)
                    }
                SettingTable.LINEAGE_SECURE ->
                    if (value != null) {
                        LineageSettings.Secure.putStringForUser(resolver, key.name, value, user)
                    } else {
                        deleteLineage(LineageSettings.CALL_METHOD_DELETE_SECURE, key.name)
                    }
                SettingTable.PROPERTY ->
                    if (key.name.startsWith("persist.sys.")) {
                        SystemProperties.set(key.name, value.orEmpty())
                        true
                    } else {
                        false
                    }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to write $key", e)
            false
        }

    /** The validators of LineageSettings refuse null, so the row has to go. */
    private fun deleteLineage(method: String, name: String): Boolean {
        val args = Bundle()
        args.putInt(LineageSettings.CALL_METHOD_USER_KEY, UserHandle.USER_CURRENT)
        resolver.call(LineageSettings.AUTHORITY, method, name, args)
        return true
    }

    private companion object {
        const val TAG = "AeonLabSettingStore"
    }
}
