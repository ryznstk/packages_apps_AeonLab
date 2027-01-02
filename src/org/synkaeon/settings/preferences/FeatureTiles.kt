/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.OptionalSectionDividerMixin
import com.android.settingslib.widget.theme.R as ThemeR
import org.synkaeon.settings.utils.AeonLabStyle
import org.synkaeon.settings.widget.ImageVectorDrawable
import org.synkaeon.settings.widget.MorphShapeDrawable
import org.synkaeon.settings.widget.featureIcon
import org.synkaeon.settings.widget.featureShape

/** A preference that takes one of the two columns of a page, or both when it is wide. */
interface GridTile : OptionalSectionDividerMixin {
    val isWide: Boolean

    /** Called before the page is shown. */
    fun setWide(wide: Boolean)
}

object FeatureTiles {
    /**
     * Puts the tiles of [group] next to each other in pairs. One that is left over, or has none
     * next to it, takes both columns.
     */
    @JvmStatic
    fun arrange(group: PreferenceGroup) {
        val run = mutableListOf<GridTile>()
        fun close() {
            run.forEachIndexed { i, tile -> tile.setWide(i == run.lastIndex && run.size % 2 == 1) }
            run.clear()
        }
        for (i in 0 until group.preferenceCount) {
            val preference = group.getPreference(i)
            if (!preference.isVisible) continue
            if (preference is GridTile && preference !is CategoryCardPreference) {
                run += preference
                continue
            }
            close()
            if (preference is PreferenceGroup) arrange(preference)
        }
        close()
    }

    @JvmStatic
    fun layout(wide: Boolean) = if (wide) R.layout.feature_tile_wide else R.layout.feature_tile

    /** Binds the badge of [preference]; the texts and the switch bind as in any row. */
    @JvmStatic
    fun bind(preference: Preference, holder: PreferenceViewHolder, active: Boolean) {
        val context = preference.context
        val tile = holder.itemView
        val enabled = preference.isEnabled
        tile.isSelected = active
        tile.alpha = if (enabled) 1f else DISABLED_ALPHA
        holder.findViewById(R.id.feature_chevron)?.visibility =
            if (preference is FeatureTilePreference) View.VISIBLE else View.GONE

        val badge = holder.findViewById(R.id.feature_badge) as ImageView
        badge.background = MorphShapeDrawable(context.getColor(
            if (active) ThemeR.color.settingslib_materialColorPrimary
            else ThemeR.color.settingslib_materialColorSecondaryContainer),
            featureShape(preference.key))
        badge.setImageDrawable(ImageVectorDrawable(featureIcon(preference.key)).apply {
            setTint(context.getColor(
                if (active) ThemeR.color.settingslib_materialColorOnPrimary
                else ThemeR.color.settingslib_materialColorOnSecondaryContainer))
        })
        val title = holder.findViewById(android.R.id.title) as? TextView
        val summary = holder.findViewById(android.R.id.summary) as? TextView
        title?.setTextColor(context.getColor(
            if (active) ThemeR.color.settingslib_materialColorOnPrimaryContainer
            else ThemeR.color.settingslib_materialColorOnSurface))
        summary?.setTextColor(context.getColor(
            if (active) ThemeR.color.settingslib_materialColorOnPrimaryContainer
            else ThemeR.color.settingslib_materialColorOnSurfaceVariant))
    }

    private const val DISABLED_ALPHA = .5f
}

/** A tile that opens a page. */
class FeatureTilePreference(context: Context, attrs: AttributeSet?) :
    Preference(context, attrs), GridTile {

    private val expressive = AeonLabStyle.isExpressive(context)

    override var isWide = true
        private set

    init {
        if (expressive) layoutResource = FeatureTiles.layout(isWide)
    }

    override fun isSectionDivider() = expressive

    override fun setWide(wide: Boolean) {
        if (!expressive) return
        isWide = wide
        layoutResource = FeatureTiles.layout(wide)
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        if (expressive) FeatureTiles.bind(this, holder, active = false)
    }
}

/** The card at the top of a page with one live value and what it means. */
class PageHeroPreference(context: Context, attrs: AttributeSet?) :
    Preference(context, attrs), GroupSectionDividerMixin {

    /** The large text. The title says what it is, the summary explains it. */
    var value: CharSequence = ""
        set(value) {
            if (field == value) return
            field = value
            notifyChanged()
        }

    private var secondTitle: CharSequence = ""
    private var secondValue: CharSequence = ""

    /** Shows another value with its own title next to the first one. */
    fun setSecondValue(title: CharSequence, value: CharSequence) {
        if (secondTitle == title && secondValue == value) return
        secondTitle = title
        secondValue = value
        notifyChanged()
    }

    init {
        layoutResource = R.layout.page_hero
        isVisible = AeonLabStyle.isExpressive(context)
        isSelectable = false
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        (holder.findViewById(R.id.hero_value) as TextView).text = value
        holder.findViewById(R.id.hero_second)!!.visibility =
            if (secondValue.isEmpty()) View.GONE else View.VISIBLE
        (holder.findViewById(R.id.hero_second_title) as TextView).text = secondTitle
        (holder.findViewById(R.id.hero_second_value) as TextView).text = secondValue
    }
}
