/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import java.util.UUID
import org.json.JSONException
import org.json.JSONObject
import org.synkaeon.settings.utils.SettingKey

/**
 * The looks of this user, each in a folder of [root] with its description and its own copies of the
 * pictures. Nothing here is for the main thread.
 */
class LookStore(private val root: File, private val allowed: Set<SettingKey>) {

    /** "Before" first, then the newest. A folder that cannot be read is left out. */
    @Synchronized
    fun list(): List<Look> =
        root.listFiles { file -> file.isDirectory && !file.name.startsWith(UNFINISHED) }
            .orEmpty()
            .mapNotNull(::read)
            .sortedWith(compareBy<Look> { it.kind != Look.Kind.BEFORE }
                .thenByDescending { it.createdAt })

    /**
     * Keeps [look] under a new ID, with copies of its files. It only shows up once it is complete.
     *
     * @throws IOException if there is no room, or a file is gone
     */
    @Synchronized
    fun save(look: Look): Look {
        val id = UUID.randomUUID().toString()
        val unfinished = File(root, UNFINISHED + id)
        if (!unfinished.mkdirs()) throw IOException("Cannot create $unfinished")
        try {
            val copy = look.copy(
                id = id,
                wallpaper = look.wallpaper?.let { wallpaper ->
                    wallpaper.copy(image = wallpaper.image?.copyInto(unfinished, WALLPAPER))
                },
                pictures = look.pictures.mapValues { (picture, file) ->
                    file?.copyInto(unfinished, picture.id)
                },
            )
            File(unfinished, DESCRIPTION).writeText(copy.toJson().toString())
            val finished = File(root, id)
            if (!unfinished.renameTo(finished)) throw IOException("Cannot finish $finished")
            return read(finished) ?: throw IOException("Cannot read $finished")
        } finally {
            unfinished.deleteRecursively()
        }
    }

    @Synchronized
    fun delete(id: String): Boolean = folder(id).deleteRecursively()

    @Synchronized
    fun rename(id: String, name: String): Boolean {
        val look = read(folder(id)) ?: return false
        val new = File(folder(id), "$DESCRIPTION.new")
        new.writeText(look.copy(name = name).toJson().toString())
        return new.renameTo(File(folder(id), DESCRIPTION))
    }

    /** Removes what a save left behind that was cut off, for example by an empty battery. */
    @Synchronized
    fun cleanUp() {
        root.listFiles { file -> file.name.startsWith(UNFINISHED) }
            ?.forEach { it.deleteRecursively() }
    }

    private fun folder(id: String) = File(root, File(id).name)

    private fun read(dir: File): Look? =
        try {
            Look.fromJson(JSONObject(File(dir, DESCRIPTION).readText()), dir, allowed)
        } catch (e: IOException) {
            Log.w(TAG, "No look in $dir", e)
            null
        } catch (e: JSONException) {
            Log.w(TAG, "Broken look in $dir", e)
            null
        }

    private fun File.copyInto(dir: File, name: String): File {
        val end = extension.lowercase().takeIf { it.isNotEmpty() && it.length <= MAX_EXTENSION }
        return copyTo(File(dir, if (end != null) "$name.$end" else name))
    }

    companion object {
        const val MAX_SAVED = 20

        private const val TAG = "LookStore"
        private const val FOLDER = "lock_screen_looks"
        private const val DESCRIPTION = "look.json"
        private const val WALLPAPER = "wallpaper"
        private const val UNFINISHED = ".new-"
        private const val MAX_EXTENSION = 4

        /** The pictures are private, so they wait for the first unlock unlike the rest. */
        fun of(context: Context) = LookStore(
            File(context.createCredentialProtectedStorageContext().filesDir, FOLDER),
            LookPart.allKeys(context),
        )
    }
}
