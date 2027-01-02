/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.android.settings.R
import com.android.settingslib.utils.ThreadUtils
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.synkaeon.settings.fragments.lockscreen.SystemLockScreenView
import org.synkaeon.settings.preferences.LockClockFonts
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.Option
import org.synkaeon.settings.utils.OptionCatalog
import org.synkaeon.settings.utils.OptionPage
import org.synkaeon.settings.utils.SettingKey
import org.synkaeon.settings.utils.SettingValues

/** The lock screen that the editor shows. Only [apply] changes the real one. */
class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context = application
    private val store = DeviceSettingStore(context)
    private val phone = LookPhone(context, store)
    private val unlocked = context.createCredentialProtectedStorageContext()
    private val preferences = unlocked.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val draftDir = File(unlocked.cacheDir, "lock_screen_editor")
    private val looksOnDisk by lazy { LookStore.of(context) }
    /** One after the other, as they share [draftDir]. */
    private val fileWork = Mutex()

    private var stored by mutableStateOf<Map<SettingKey, String?>>(emptyMap())
    private var defaults by mutableStateOf<Map<SettingKey, String>>(emptyMap())
    private var draft by mutableStateOf(Draft())

    /** What the user changed since the editor was opened. */
    private data class Draft(
        val values: Map<SettingKey, String?> = emptyMap(),
        val font: String? = null,
        val wallpaper: LookWallpaper? = null,
        val pictures: Map<LookPicture, File?> = emptyMap(),
        val lookId: String? = null,
    )

    var isReady by mutableStateOf(false)
        private set

    /** While a look is applied or saved. */
    var isBusy by mutableStateOf(false)
        private set

    var looks by mutableStateOf<List<Look>>(emptyList())
        private set

    var templates by mutableStateOf<List<Look>>(emptyList())
        private set

    /** A text to show once. */
    @get:StringRes
    var message by mutableStateOf<Int?>(null)

    /** Goes up when the wallpaper of now has to be loaded again. */
    var wallpaperGeneration by mutableIntStateOf(0)
        private set

    private var storedFont by mutableStateOf<String?>(null)
    private var storedSubject by mutableStateOf<File?>(null)

    var favorites by mutableStateOf(readFavorites())
        private set

    val hasChanges: Boolean
        get() = draft.values.isNotEmpty() || draft.font != null || draft.wallpaper != null ||
            draft.pictures.isNotEmpty()

    val canChangeFont = phone.canChangeFont
    val font: String
        get() = draft.font ?: storedFont ?: LockClockFonts.DEFAULT
    /** The picture shows the font only once it is applied, as it is an overlay. */
    val hasOtherFont: Boolean
        get() = draft.font != null
    val canCutOut: Boolean
        get() = phone.canCutOut()
    val selectedLook: String?
        get() = draft.lookId
    val wallpaper: LookWallpaper?
        get() = draft.wallpaper
    val subject: File?
        get() =
            if (LookPicture.SUBJECT in draft.pictures) draft.pictures[LookPicture.SUBJECT]
            else storedSubject
    val clockStyle: Int
        get() = valueOf(EditorOptions.CLOCK_STYLE)?.toIntOrNull() ?: 0

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                draftDir.deleteRecursively()
                looksOnDisk.cleanUp()
            }
            defaults = withContext(Dispatchers.IO) { readDefaults() }
            templates = withContext(Dispatchers.IO) {
                LookTemplate.entries.map { it.toLook(context) }
            }
            reload()
            looks = withContext(Dispatchers.IO) { looksOnDisk.list() }
            isReady = true
        }
    }

    /** Reads what other pages and the wallpaper picker may have changed meanwhile. */
    fun refresh() {
        if (isReady && !isBusy) viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        val (values, font, subject) = withContext(Dispatchers.IO) {
            Triple(
                SettingValues.read(store, LookPart.allKeys(context)),
                phone.font(),
                phone.pictureOf(LookPicture.SUBJECT),
            )
        }
        stored = values
        storedFont = font
        storedSubject = subject
        draft = draft.copy(values = draft.values.filter { (key, value) -> !isStored(key, value) })
        wallpaperGeneration++
    }

    /** What the picture shows for [key]: of the draft, else what is stored, else the default. */
    fun valueOf(key: SettingKey): String? =
        (if (key in draft.values) draft.values[key] else stored[key]) ?: defaults[key]

    fun set(key: SettingKey, value: String) {
        val rest = draft.values - key
        draft = draft.copy(
            values = if (isStored(key, value)) rest else rest + (key to value),
            lookId = null,
        )
    }

    private fun isStored(key: SettingKey, value: String?) =
        stored[key] == value || stored[key] == null && value == defaults[key]

    fun chooseFont(font: String) {
        draft = draft.copy(font = font.takeIf { it != storedFont }, lookId = null)
    }

    /** Shows [look] instead of all that was changed so far. */
    fun choose(look: Look) {
        draft = Draft(
            values = look.values.filter { (key, value) -> stored[key] != value },
            font = look.font?.takeIf { canChangeFont && it != storedFont },
            wallpaper = look.wallpaper,
            pictures = look.pictures,
            lookId = look.id,
        )
    }

    /** The look [step] places after the chosen one, for swiping. */
    fun chooseNext(step: Int) {
        val all = looks + templates
        if (all.isEmpty()) return
        val index = all.indexOfFirst { it.id == draft.lookId }
        choose(all[if (index < 0) 0 else (index + step).mod(all.size)])
    }

    fun chooseWallpaper(uri: Uri) = work(R.string.lock_editor_no_picture) {
        draftDir.mkdirs()
        val file = File(draftDir, "picked-${System.currentTimeMillis()}")
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No $uri")
        input.use { file.outputStream().use(it::copyTo) }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0) throw IOException("Not a picture: $uri")
        withContext<Unit>(Dispatchers.Main) {
            // The subject belongs to the old picture
            draft = draft.copy(
                wallpaper = LookWallpaper(image = file),
                pictures = draft.pictures + (LookPicture.SUBJECT to null),
                lookId = null,
            )
        }
        null
    }

    /** Applies what the picture shows. Before the first time it keeps what was there. */
    fun apply(onDone: () -> Unit) {
        val look = draft.toLook()
        work(R.string.lock_editor_no_before) {
            if (looksOnDisk.list().none { it.kind == Look.Kind.BEFORE }) {
                draftDir.mkdirs()
                looksOnDisk.save(phone.read(Look.Kind.BEFORE, "", draftDir))
            }
            val result = LookApplier(store, phone).apply(look)
            if (result != LookApplier.Result.NO_WALLPAPER) phone.cutOutIfMissing()
            withContext<Unit>(Dispatchers.Main) {
                when (result) {
                    LookApplier.Result.DONE -> {
                        draft = Draft()
                        onDone()
                    }
                    // Only what is missing stays in the draft
                    LookApplier.Result.PARTLY -> draft = draft.copy(font = null, wallpaper = null)
                    LookApplier.Result.NO_WALLPAPER -> {}
                }
            }
            when (result) {
                LookApplier.Result.DONE -> null
                LookApplier.Result.PARTLY -> R.string.lock_editor_partly
                LookApplier.Result.NO_WALLPAPER -> R.string.lock_editor_no_wallpaper
            }
        }
    }

    /** Keeps what the picture shows as a look of its own, without applying it. */
    fun saveLook(name: String) {
        val changes = draft
        if (!canSave) return
        work(R.string.lock_editor_not_saved) {
            draftDir.mkdirs()
            val now = phone.read(Look.Kind.SAVED, name, draftDir)
            val saved = looksOnDisk.save(
                now.copy(
                    values = now.values + changes.values,
                    font = changes.font ?: now.font,
                    wallpaper = changes.wallpaper ?: now.wallpaper,
                    pictures = now.pictures + changes.pictures,
                ))
            withContext<Unit>(Dispatchers.Main) { draft = draft.copy(lookId = saved.id) }
            null
        }
    }

    val canSave: Boolean
        get() = looks.count { it.kind == Look.Kind.SAVED } < LookStore.MAX_SAVED

    fun renameLook(id: String, name: String) = work(R.string.lock_editor_not_saved) {
        looksOnDisk.rename(id, name)
        null
    }

    fun deleteLook(id: String) = work(R.string.lock_editor_not_saved) {
        withContext<Unit>(Dispatchers.Main) {
            // Its wallpaper goes with it
            if (draft.lookId == id || usesFilesOf(id)) draft = Draft()
        }
        looksOnDisk.delete(id)
        null
    }

    private fun usesFilesOf(id: String) =
        (draft.pictures.values + draft.wallpaper?.image).any { it?.parentFile?.name == id }

    fun toggleFavorite(clock: Int) {
        favorites = if (clock in favorites) favorites - clock else favorites + clock
        preferences.edit().putStringSet(FAVORITES, favorites.map(Int::toString).toSet()).apply()
    }

    private fun readFavorites(): Set<Int> =
        preferences.getStringSet(FAVORITES, emptySet()).orEmpty()
            .mapNotNullTo(LinkedHashSet()) { it.toIntOrNull() }

    /** All settings that the picture shows, as SystemUI takes them for a preview. */
    fun previewValues(): Map<String, String> {
        val values = HashMap<String, String>()
        for (key in stored.keys) {
            if (key == EditorOptions.CLOCK_FACE) continue
            values[key.name] = valueOf(key) ?: continue
        }
        return values
    }

    /** SystemUI knows the wallpaper that is set better than the small one here. */
    fun previewExtras(picture: EditorPicture?): SystemLockScreenView.Extras {
        val isGoogleClock = clockStyle == 0
        val face = EditorOptions.CLOCK_FACE
        return SystemLockScreenView.Extras(
            colors = picture?.colors.takeIf { wallpaper != null || isGoogleClock },
            clockFace =
                if (isGoogleClock && face in draft.values) draft.values[face] ?: DEFAULT_FACE
                else null,
        )
    }

    private fun Draft.toLook() = Look(
        id = "",
        kind = Look.Kind.SAVED,
        name = "",
        createdAt = 0,
        values = values,
        font = font,
        wallpaper = wallpaper,
        pictures = pictures,
    )

    /** Runs [block] to its end, also if the editor is closed. It returns a message or null. */
    private fun work(@StringRes failure: Int, block: suspend () -> Int?) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            val result = withContext(NonCancellable + Dispatchers.IO) {
                fileWork.withLock {
                    try {
                        block()
                    } catch (e: IOException) {
                        Log.w(TAG, "No file", e)
                        failure
                    } catch (e: RuntimeException) {
                        // From a content provider or the wallpaper service
                        Log.w(TAG, "Did not work", e)
                        failure
                    }
                }
            }
            message = result
            looks = withContext(Dispatchers.IO) { looksOnDisk.list() }
            reload()
            isBusy = false
        }
    }

    private fun readDefaults(): Map<SettingKey, String> {
        val catalog = OptionCatalog(context, store)
        val defaults = HashMap<SettingKey, String>()
        for (page in PAGES) {
            for (option in catalog.optionsOf(page)) {
                Option.normalize(option.default, option.kind)?.let { defaults[option.key] = it }
            }
        }
        for (option in TABLES.flatten()) defaults[option.key] = option.default
        defaults[EditorOptions.CLOCK_STYLE] = "0"
        defaults[EditorOptions.BIG_WIDGETS] = "none"
        defaults[EditorOptions.SMALL_WIDGETS] = "none"
        return defaults
    }

    override fun onCleared() {
        // A look that is still applied needs them, and the next editor removes them
        if (!isBusy) ThreadUtils.postOnBackgroundThread(Runnable { draftDir.deleteRecursively() })
    }

    private companion object {
        const val TAG = "LockScreenEditor"
        const val PREFERENCES = "lock_screen_editor"
        const val FAVORITES = "favorite_clocks"

        /** What ClockRegistry of SystemUI takes without a choice. */
        const val DEFAULT_FACE = """{"clockId":"DEFAULT"}"""

        val PAGES = listOf(
            OptionPage.CUSTOM_CLOCK, OptionPage.LOCK_SCREEN_WIDGETS, OptionPage.WALLPAPER_DEPTH,
            OptionPage.SHORTCUT_STYLE,
        )
        val TABLES = listOf(
            EditorOptions.CLOCK, EditorOptions.WIDGETS, EditorOptions.SHORTCUTS,
            EditorOptions.DEPTH, EditorOptions.NOTIFICATIONS, EditorOptions.AOD,
        )
    }
}
