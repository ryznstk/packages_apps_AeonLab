/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments;

import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceScreen;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.android.settings.R;

import org.synkaeon.settings.preferences.FeatureTiles;
import org.synkaeon.settings.preferences.GridTile;
import org.synkaeon.settings.widget.FeatureTileView;

/** A page of Aeon Lab that shows its features as tiles in two columns. */
public abstract class TilePageFragment extends AeonLabPageFragment {

    @Override
    protected RecyclerView.Adapter onCreateAdapter(PreferenceScreen preferenceScreen) {
        FeatureTiles.arrange(preferenceScreen);
        return super.onCreateAdapter(preferenceScreen);
    }

    @Override
    public RecyclerView.LayoutManager onCreateLayoutManager() {
        return TileGrid.createLayoutManager(requireContext(), this::getListView);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TileGrid.addSpacing(getListView());
    }

    /** The two columns, shared with the main page. */
    public static final class TileGrid {
        private static final int COLUMNS = 2;

        private TileGrid() {}

        /** Gives the list once it exists. */
        public interface ListSupplier {
            RecyclerView get();
        }

        private static Preference itemAt(RecyclerView list, int position) {
            return list != null && position >= 0
                    && list.getAdapter() instanceof PreferenceGroupAdapter adapter
                    && position < adapter.getItemCount() ? adapter.getItem(position) : null;
        }

        /** The fragment has no list yet when it asks for the manager, so {@code list} gives it later. */
        public static GridLayoutManager createLayoutManager(Context context, ListSupplier list) {
            final GridLayoutManager manager = new GridLayoutManager(context, COLUMNS);
            manager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override
                public int getSpanSize(int position) {
                    return itemAt(list.get(), position) instanceof GridTile tile && !tile.isWide()
                            ? 1 : COLUMNS;
                }
            });
            return manager;
        }

        public static void addSpacing(RecyclerView list) {
            final int gap = list.getResources().getDimensionPixelSize(R.dimen.synk_card_gap);
            final int margin = list.getResources().getDimensionPixelSize(R.dimen.synk_page_margin);
            list.addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override
                public void getItemOffsets(@NonNull Rect outRect, @NonNull View child,
                        @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                    final int position = parent.getChildAdapterPosition(child);
                    if (!(itemAt(parent, position) instanceof GridTile tile)
                            || !tile.isSectionDivider()) return;
                    final GridLayoutManager.LayoutParams params =
                            (GridLayoutManager.LayoutParams) child.getLayoutParams();
                    final boolean single = params.getSpanSize() == 1;
                    final int index = params.getSpanIndex();
                    // A wide tile brings these itself, for pages without columns.
                    if (single || !(child instanceof FeatureTileView)) {
                        outRect.left = margin;
                        outRect.right = margin;
                        outRect.bottom = gap;
                    }
                    // Rows above have no space below them.
                    final int above = position - 1 - (single ? index : 0);
                    final Preference previous = itemAt(parent, above);
                    if (previous != null && !(previous instanceof GridTile)
                            && !(previous instanceof androidx.preference.PreferenceGroup)) {
                        outRect.top = gap;
                    }
                    if (!single) return;
                    final boolean rtl =
                            parent.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                    if ((index == 0) != rtl) outRect.right = gap / 2; else outRect.left = gap / 2;
                }
            });
        }
    }
}
