/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.theme.R as ThemeR
import org.synkaeon.settings.utils.AeonLabStyle
import org.synkaeon.settings.utils.WholeScreen
import org.synkaeon.settings.widget.CategoryCardView
import org.synkaeon.settings.widget.EntranceMotion
import org.synkaeon.settings.widget.ImageVectorDrawable
import org.synkaeon.settings.widget.MorphShapeDrawable
import org.synkaeon.settings.widget.featureIcon

/** Draws the colour, shape and icon of a Aeon Lab category. The icon is `android:icon`. */
abstract class CategoryAccentPreference(
    context: Context, attrs: AttributeSet?, @LayoutRes layout: Int,
    protected val expressive: Boolean,
) : Preference(context, attrs), GroupSectionDividerMixin {

    private val accent: Int
    private val onAccent: Int
    private val shape: Int
    private var entrancePlayed = false

    /** Whether this row starts the entrance of the page's rows. */
    protected open val startsEntrance = true

    init {
        if (expressive) layoutResource = layout
        val a = context.obtainStyledAttributes(attrs, R.styleable.CategoryAccentPreference)
        accent = a.getColor(R.styleable.CategoryAccentPreference_accentColor, 0)
        onAccent = a.getColor(R.styleable.CategoryAccentPreference_onAccentColor, 0)
        shape = a.getInt(R.styleable.CategoryAccentPreference_morphShape, 0)
        a.recycle()
        // The pane is too narrow for the icons that show a tablet.
        val wholeScreen = WholeScreen.wrap(context)
        if (wholeScreen !== context) {
            val iconRes = attrs?.getAttributeResourceValue(ANDROID_NS, "icon", 0) ?: 0
            if (iconRes != 0) icon = wholeScreen.getDrawable(iconRes)
        }
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        if (!expressive) return
        (holder.itemView as CategoryCardView).setAccent(accent, shape)
        val badge = holder.findViewById(R.id.category_badge) as ImageView
        // On a light theme the card is nearly as light as the accent, so the badge swaps them.
        val night = context.resources.configuration.isNightModeActive
        badge.background = MorphShapeDrawable(if (night) accent else onAccent, shape)
        // A header without an icon belongs to a feature and shows the icon of its tile.
        val glyph = icon?.mutate()
            ?: ImageVectorDrawable(featureIcon(key?.removeSuffix(HEADER_SUFFIX)))
        glyph.setTint(if (night) onAccent else accent)
        badge.setImageDrawable(glyph)
        if (startsEntrance && !entrancePlayed) {
            entrancePlayed = true
            holder.itemView.alpha = 0f
            holder.itemView.post { EntranceMotion.play(holder.itemView) }
        }
    }
}

private const val HEADER_SUFFIX = "_header"
private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

/** A category on the main page of Aeon Lab, as a large card. */
class CategoryCardPreference(context: Context, attrs: AttributeSet?) :
    CategoryAccentPreference(context, attrs, R.layout.category_card,
        AeonLabStyle.isMainPageExpressive(context)), GridTile {

    /** Takes the full width instead of one of the two columns. */
    override val isWide: Boolean

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.CategoryAccentPreference)
        isWide = !expressive || a.getBoolean(R.styleable.CategoryAccentPreference_wide, false)
        a.recycle()
        if (!expressive) rowIcon(key)?.let { setIcon(it) }
    }

    override fun isSectionDivider() = expressive

    /** The icon of a plain row, which brings its own badge. */
    private fun rowIcon(key: String?): Int? = when (key) {
        "system_style" -> R.drawable.ic_aeonlab_system_style
        "themes" -> R.drawable.ic_aeonlab_themes
        "lock_screen" -> R.drawable.ic_aeonlab_lock_screen
        "status_bar" -> R.drawable.ic_aeonlab_status_bar
        "quick_settings" -> R.drawable.ic_aeonlab_quick_settings
        "notifications" -> R.drawable.ic_aeonlab_notifications
        "power_menu" -> R.drawable.ic_aeonlab_power_menu
        "miscellaneous" -> R.drawable.ic_aeonlab_miscellaneous
        "changed_options" -> R.drawable.ic_aeonlab_changed_options
        "backup_restore" -> R.drawable.ic_aeonlab_backup_restore
        else -> null
    }

    // Set in XML.
    override fun setWide(wide: Boolean) = Unit

    // The main page starts it, see SynkaeonSettings.
    override val startsEntrance get() = false
}

/** The header at the top of a category's page. */
class CategoryHeaderPreference(context: Context, attrs: AttributeSet?) :
    CategoryAccentPreference(context, attrs, R.layout.category_header,
        AeonLabStyle.isExpressive(context)) {
    init {
        isSelectable = false
        isVisible = expressive
    }
}

/** The entry of the About page, as a card with the logo. */
class AboutCardPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {
    init {
        if (AeonLabStyle.isMainPageExpressive(context)) layoutResource = R.layout.synk_hero
    }
}

/** A section of a page, with its title in the colour of the theme. */
class SectionPreferenceCategory(context: Context, attrs: AttributeSet?) :
    PreferenceCategory(context, attrs) {

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        if (!AeonLabStyle.isExpressive(context)) return
        val title = holder.findViewById(android.R.id.title) as? TextView ?: return
        title.setTextAppearance(ThemeR.style.TextAppearance_SettingsLib_BodyMedium)
        title.setTextColor(context.getColor(ThemeR.color.settingslib_materialColorPrimary))
    }
}
