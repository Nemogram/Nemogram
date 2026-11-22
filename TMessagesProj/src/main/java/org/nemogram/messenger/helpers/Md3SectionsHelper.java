package org.nemogram.messenger.helpers;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;

import org.nemogram.messenger.NemoConfig;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SectionsScrollView;
import org.telegram.ui.Components.TranslateAlert3;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.SettingsActivity;

import java.lang.Boolean;

public class Md3SectionsHelper {

    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path path = new Path();
    private static final RectF rect = new RectF();
    private static final float[] radii = new float[8];
    private static final Paint splitDividerPaint = new Paint();

    static {
        paint.setStyle(Paint.Style.FILL);
    }

    public static boolean isEnabled() {
        return NemoConfig.md3SectionsStyle;
    }

    public static int shadowHeightDp(UItem nextItem, int stockDp) {
        if (!isEnabled()) return stockDp;
        return nextItem != null && isHeaderViewType(nextItem.viewType) ? 10 : 16;
    }

    public static boolean isHeaderViewType(int viewType) {
        return viewType == UniversalAdapter.VIEW_TYPE_HEADER
            || viewType == UniversalAdapter.VIEW_TYPE_BLACK_HEADER
            || viewType == UniversalAdapter.VIEW_TYPE_LARGE_HEADER
            || viewType == UniversalAdapter.VIEW_TYPE_ANIMATED_HEADER;
    }

    public static void markMerged(View view, boolean withPrev, boolean withNext) {
        if (!isEnabled()) return;
        view.setTag(R.id.md3_merge_with_prev, withPrev ? Boolean.TRUE : null);
        view.setTag(R.id.md3_merge_with_next, withNext ? Boolean.TRUE : null);
    }

    private static boolean isMergedWithPrev(View view) {
        return view != null && view.getTag(R.id.md3_merge_with_prev) == Boolean.TRUE;
    }

    private static boolean isMergedWithNext(View view) {
        return view != null && view.getTag(R.id.md3_merge_with_next) == Boolean.TRUE;
    }

    /** Theme.dividerPaint is hidden while section children draw, so vertical split lines need their own */
    public static Paint getSplitDividerPaint(Theme.ResourcesProvider resourcesProvider) {
        if (!isEnabled()) return Theme.dividerPaint;
        splitDividerPaint.setColor(Theme.getColor(Theme.key_divider, resourcesProvider));
        return splitDividerPaint;
    }

    public static boolean isDetachedHeaderCell(View view) {
        return isEnabled() && (view instanceof HeaderCell || view instanceof TranslateAlert3.Header) && !isMergedWithPrev(view) && !isMergedWithNext(view);
    }

    private static float outerR() {
        return AndroidUtilities.dp(20f);
    }

    private static float innerR() {
        return AndroidUtilities.dp(4f);
    }

    private static int gap() {
        return AndroidUtilities.dp(2f);
    }

    // ripple-check (asRippleCheck) rows render as the MD3 "primary toggle" pill — full pill rounding
    // (height/2) when the row stands alone; if stacked with content, the inner side falls back to
    // `innerR` like any other section corner.
    private static float outerRForChild(View child) {
        if (child instanceof TextCheckCell && ((TextCheckCell) child).drawCheckRipple) {
            return child.getHeight() / 2f;
        }
        return outerR();
    }

    public static void drawSectionsBackgrounds(Canvas canvas, RecyclerListView listView) {
        if (!listView.hasSections()) return;
        int bgColor = Theme.getColor(Theme.key_windowBackgroundWhite, listView.resourcesProvider);
        for (int i = 0; i < listView.getChildCount(); i++) {
            View child = listView.getChildAt(i);
            if (child == null || child.getVisibility() != View.VISIBLE || child.getAlpha() <= 0f) continue;
            if (!listView.isVisualSectionItem(child)) continue;
            final float tR;
            final float bR;
            float[] radiiPair = computeRadii(listView, child, i);
            tR = radiiPair[0];
            bR = radiiPair[1];
            rect.set(
                child.getLeft(),
                RecyclerListView.top(child),
                child.getRight(),
                RecyclerListView.bottom(child)
            );
            setRadii(tR, bR);
            path.rewind();
            path.addRoundRect(rect, radii, Path.Direction.CW);
            paint.setColor(multAlpha(bgColor, child.getAlpha()));
            canvas.drawPath(path, paint);
        }
    }

    public static void clipChild(Canvas canvas, View child, RecyclerListView listView) {
        if (child == null || !listView.hasSections() || !listView.isVisualSectionItem(child)) return;
        int index = listView.indexOfChild(child);
        float[] radiiPair = computeRadii(listView, child, index);
        rect.set(
            child.getX(),
            RecyclerListView.top(child),
            child.getX() + child.getWidth(),
            RecyclerListView.bottom(child)
        );
        setRadii(radiiPair[0], radiiPair[1]);
        path.rewind();
        path.addRoundRect(rect, radii, Path.Direction.CW);
        canvas.clipPath(path);
    }

    private static float[] computeRadii(RecyclerListView listView, View child, int childIndex) {
        View prev = childIndex >= 0 ? visualSibling(listView, childIndex, false) : null;
        View next = childIndex >= 0 ? visualSibling(listView, childIndex, true) : null;
        return md3Radii(
            child,
            prev != null && listView.isVisualSectionItem(prev) ? prev : null,
            next != null && listView.isVisualSectionItem(next) ? next : null
        );
    }

    private static View visualSibling(RecyclerListView listView, int fromIndex, boolean forward) {
        int step = forward ? 1 : -1;
        int i = fromIndex + step;
        while (i >= 0 && i < listView.getChildCount()) {
            View v = listView.getChildAt(i);
            if (v != null && v.getVisibility() == View.VISIBLE && v.getAlpha() > 0.01f) {
                return v;
            }
            i += step;
        }
        return null;
    }

    // MD3 corner radii for an attached section child, via the same visual-sibling walk the
    // background/clip paths use. null result = not a section / not attached → caller falls back to stock.
    private static float[] sectionRadiiFor(RecyclerListView listView, View child) {
        if (!listView.hasSections() || !listView.isVisualSectionItem(child)) return null;
        int index = listView.indexOfChild(child);
        if (index < 0) return null;
        return computeRadii(listView, child, index);
    }

    private static float[] md3Radii(View child, View prev, View next) {
        float outer = outerRForChild(child);
        float tR;
        if (isMergedWithPrev(child) || isMergedWithNext(prev)) {
            tR = 0f;
        } else {
            tR = prev != null ? innerR() : outer;
        }
        float bR;
        if (isMergedWithNext(child) || isMergedWithPrev(next)) {
            bR = 0f;
        } else {
            bR = next != null ? innerR() : outer;
        }
        return new float[] { tR, bR };
    }

    public static Drawable makeClipBackground(RecyclerListView listView, View child) {
        float[] radiiPair = sectionRadiiFor(listView, child);
        if (radiiPair == null) return null;
        final float tR = radiiPair[0];
        final float bR = radiiPair[1];
        final int bgColor = Theme.getColor(Theme.key_windowBackgroundWhite, listView.resourcesProvider);
        final int cw = child.getWidth();
        final int ch = child.getHeight();
        final float[] radiiArr = new float[] { tR, tR, tR, tR, bR, bR, bR, bR };
        return new Drawable() {
            private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path clipPath = new Path();
            private final RectF tmp = new RectF();

            @Override
            public void draw(Canvas canvas) {
                canvas.save();
                tmp.set(0f, 0f, cw, ch);
                clipPath.rewind();
                clipPath.addRoundRect(tmp, radiiArr, Path.Direction.CW);
                canvas.clipPath(clipPath);
                bgPaint.setColor(ColorUtils.setAlphaComponent(bgColor, bgPaint.getAlpha()));
                canvas.drawRect(tmp, bgPaint);
                canvas.restore();
            }

            @Override
            public void setAlpha(int alpha) {
                bgPaint.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(ColorFilter cf) {}

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSPARENT;
            }
        };
    }

    public static void applyScrimClip(Canvas canvas, View child) {
        if (!(child.getParent() instanceof RecyclerListView)) return;
        RecyclerListView listView = (RecyclerListView) child.getParent();
        if (!listView.hasSections() || !listView.isVisualSectionItem(child)) return;
        rect.set(0f, 0f, child.getWidth(), child.getHeight());
        path.rewind();
        if (isEnabled()) {
            float[] radiiPair = sectionRadiiFor(listView, child);
            if (radiiPair == null) return;
            setRadii(radiiPair[0], radiiPair[1]);
            path.addRoundRect(rect, radii, Path.Direction.CW);
        } else {
            // stock-fallback: mirror stock clipChild's adapter-position neighbour lookup
            int position = listView.getChildAdapterPosition(child);
            View prevView = position != RecyclerView.NO_POSITION ? listView.findViewByPosition(position - 1) : null;
            View nextView = position != RecyclerView.NO_POSITION ? listView.findViewByPosition(position + 1) : null;
            boolean prev = prevView != null && listView.isVisualSectionItem(prevView);
            boolean next = nextView != null && listView.isVisualSectionItem(nextView);
            if (prev && next) return;
            if (!prev && !next) {
                path.addRoundRect(rect, listView.sectionRadius, listView.sectionRadius, Path.Direction.CW);
            } else if (!prev) {
                path.addRoundRect(rect, listView.sectionRadiusTop, Path.Direction.CW);
            } else {
                path.addRoundRect(rect, listView.sectionRadiusBottom, Path.Direction.CW);
            }
        }
        canvas.clipPath(path);
    }

    public static void augmentItemOffsets(Rect outRect, RecyclerView listView, View view) {
        // disappearing holders in a change animation have no adapter position anymore; without the
        // layout-position fallback they'd lose the gap and jump while fading out. their layout
        // position indexes the old list, so the is-last test against the new count is skipped too
        int adapterPosition = listView.getChildAdapterPosition(view);
        boolean disappearing = adapterPosition == RecyclerView.NO_POSITION;
        int position = disappearing ? listView.getChildLayoutPosition(view) : adapterPosition;
        boolean isLast = !disappearing && position == (listView.getAdapter() != null ? listView.getAdapter().getItemCount() : 0) - 1;
        if (position >= 0 && !isLast && !isMergedWithNext(view)) {
            outRect.bottom += gap();
        }
    }

    public static void applySettingCellIcon(
        View iconLayout,
        ImageView iconView,
        int topColor,
        int bottomColor,
        SettingsActivity.SettingCell.Background cellBackground
    ) {
        if (!isEnabled()) return;

        resizeSquare(iconLayout, 36);
        resizeSquare(iconView, 24);
        applyIconColors(iconView, topColor, cellBackground);
    }

    public static void applyTextCellColorfulIcon(
        ImageView iconView,
        int topColor,
        int bottomColor,
        SettingsActivity.SettingCell.Background cellBackground
    ) {
        if (!isEnabled()) return;
        iconView.setTranslationX(0f);
        applyIconColors(iconView, topColor, cellBackground);
    }

    private static void applyIconColors(ImageView iconView, int topColor, SettingsActivity.SettingCell.Background cellBackground) {
        int bg = MonetHelper.getSettingsIconContainerColor(topColor);
        int fg = MonetHelper.getSettingsIconContainerForegroundColor(Color.WHITE);
        iconView.setColorFilter(new android.graphics.PorterDuffColorFilter(fg, android.graphics.PorterDuff.Mode.SRC_IN));
        cellBackground.md3FlatColor = bg;
    }

    private static void resizeSquare(View view, int dp) {
        int size = AndroidUtilities.dp(dp);
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp == null) return;
        if (lp.width != size) {
            lp.width = size;
            lp.height = size;
            view.setLayoutParams(lp);
        }
    }

    public static void styleHeaderCell(HeaderCell cell) {
        cell.setBackgroundColor(0);
        cell.setBottomMargin(4);
        android.widget.TextView tv = cell.getTextView();
        if (tv == null) return;
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f);
        tv.setTypeface(AndroidUtilities.bold());
        tv.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader));
    }


    public static void drawScrollSectionsBackgrounds(Canvas canvas, View content, java.util.List<View> rows, Theme.ResourcesProvider resourcesProvider) {
        canvas.save();
        canvas.translate(content.getX(), content.getY());
        drawRowsBackgrounds(canvas, content, rows, resourcesProvider, true);
        canvas.restore();
    }

    public static void clipScrollSectionChild(Canvas canvas, View content, java.util.List<View> rows, View child) {
        clipRowsChild(canvas, content, rows, child, true);
    }

    public static void setupOwnSections(View item, ViewGroup container) {
        if (!isEnabled()) return;
        item.setTag(RecyclerListView.TAG_NOT_SECTION);
        container.setTag(R.id.md3_own_sections, Boolean.TRUE);
        final int inset = AndroidUtilities.dp(12f);
        for (int i = 0; i < container.getChildCount(); i++) {
            final View child = container.getChildAt(i);
            if (child instanceof HeaderCell) styleHeaderCell((HeaderCell) child);
            if (child instanceof TextInfoPrivacyCell) {
                final View textView = ((TextInfoPrivacyCell) child).getTextView();
                if (textView != null && textView.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    final ViewGroup.MarginLayoutParams textLp = (ViewGroup.MarginLayoutParams) textView.getLayoutParams();
                    textLp.leftMargin += inset;
                    textLp.rightMargin += inset;
                }
            }
            if (!SectionsScrollView.isSectionView(child)) continue;
            if (!(child.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) continue;
            final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
            lp.leftMargin = inset;
            lp.rightMargin = inset;
        }
    }

    public static void drawOwnSectionsBackgrounds(Canvas canvas, ViewGroup container) {
        if (container.getTag(R.id.md3_own_sections) != Boolean.TRUE) return;
        drawRowsBackgrounds(canvas, container, getVisibleChildren(container), null, false);
    }

    public static void clipOwnSectionChild(Canvas canvas, ViewGroup container, View child) {
        if (container.getTag(R.id.md3_own_sections) != Boolean.TRUE) return;
        clipRowsChild(canvas, container, getVisibleChildren(container), child, false);
    }

    private static java.util.List<View> getVisibleChildren(ViewGroup container) {
        final java.util.ArrayList<View> result = new java.util.ArrayList<>();
        for (int i = 0; i < container.getChildCount(); i++) {
            final View child = container.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE) result.add(child);
        }
        return result;
    }

    private static void drawRowsBackgrounds(Canvas canvas, View content, java.util.List<View> rows, Theme.ResourcesProvider resourcesProvider, boolean fullWidth) {
        final int bgColor = Theme.getColor(Theme.key_windowBackgroundWhite, resourcesProvider);
        for (int i = 0; i < rows.size(); i++) {
            final View row = rows.get(i);
            if (!SectionsScrollView.isSectionView(row)) continue;
            path.rewind();
            addRowPath(path, content, rows, i, fullWidth);
            paint.setColor(multAlpha(bgColor, getAlphaInContent(row, content) * content.getAlpha()));
            canvas.drawPath(path, paint);
        }
    }

    private static void clipRowsChild(Canvas canvas, View content, java.util.List<View> rows, View child, boolean fullWidth) {
        path.rewind();
        for (int i = 0; i < rows.size(); i++) {
            if (isInsideOf(rows.get(i), child, content)) addRowPath(path, content, rows, i, fullWidth);
        }
        if (!path.isEmpty()) canvas.clipPath(path);
    }

    private static void addRowPath(Path target, View content, java.util.List<View> rows, int index, boolean fullWidth) {
        final View row = rows.get(index);
        float x = 0f;
        float y = 0f;
        View v = row;
        while (v != null && v != content) {
            x += v.getX();
            y += v.getY();
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        final boolean isSection = SectionsScrollView.isSectionView(row);
        if (fullWidth && isSection) {
            rect.set(content.getPaddingLeft(), y, content.getWidth() - content.getPaddingRight(), y + row.getHeight());
        } else {
            rect.set(x, y, x + row.getWidth(), y + row.getHeight());
        }
        final ViewGroup.LayoutParams params = row.getLayoutParams();
        if (row.getParent() != content && params instanceof ViewGroup.MarginLayoutParams) {
            rect.top -= ((ViewGroup.MarginLayoutParams) params).topMargin;
            rect.bottom += ((ViewGroup.MarginLayoutParams) params).bottomMargin;
        }
        if (!isSection) {
            target.addRect(rect, Path.Direction.CW);
            return;
        }
        final float alpha = getAlphaInContent(row, content);
        View prev = null;
        View next = null;
        if (index > 0) {
            final View candidate = rows.get(index - 1);
            if (SectionsScrollView.isSectionView(candidate) && Math.abs(getAlphaInContent(candidate, content) - alpha) <= 0.1f) prev = candidate;
        }
        if (index + 1 < rows.size()) {
            final View candidate = rows.get(index + 1);
            if (SectionsScrollView.isSectionView(candidate) && Math.abs(getAlphaInContent(candidate, content) - alpha) <= 0.1f) next = candidate;
        }
        final float[] pair = md3Radii(row, prev, next);
        final float tR = pair[0], bR = pair[1];
        if (prev != null && tR > 0f) rect.top += gap() / 2f;
        if (next != null && bR > 0f) rect.bottom -= gap() / 2f;
        setRadii(tR, bR);
        target.addRoundRect(rect, radii, Path.Direction.CW);
    }

    private static float getAlphaInContent(View view, View content) {
        float alpha = 1f;
        View v = view;
        while (v != null && v != content) {
            alpha *= v.getAlpha();
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        return alpha;
    }

    private static boolean isInsideOf(View view, View ancestor, View content) {
        View v = view;
        while (v != null && v != content) {
            if (v == ancestor) return true;
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        return false;
    }

    public static void styleScrollHeaderCell(HeaderCell cell) {
        if (!isEnabled() || cell.getTextView() == null) return;
        View parent = (View) cell.getParent();
        while (parent != null && !(parent instanceof SectionsScrollView)) parent = parent.getParent() instanceof View ? (View) parent.getParent() : null;
        if (parent == null) return;
        styleHeaderCell(cell);
        cell.setHeight(40);
        if (cell.getTextView().getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) cell.getTextView().getLayoutParams();
            lp.leftMargin = AndroidUtilities.dp(8f);
            lp.rightMargin = AndroidUtilities.dp(8f);
        }
    }

    public static void styleTranslateHeader(TranslateAlert3.Header header, Theme.ResourcesProvider resourcesProvider) {
        if (!isEnabled()) return;
        header.setPadding(header.getPaddingLeft(), AndroidUtilities.dp(17f), header.getPaddingRight(), header.getPaddingBottom());
        final int color = Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, resourcesProvider);
        for (android.widget.TextView tv : new android.widget.TextView[] { header.text1View, header.text2View, header.text3View }) {
            tv.setTypeface(AndroidUtilities.bold());
            tv.setTextColor(color);
        }
    }

    private static void setRadii(float top, float bottom) {
        radii[0] = top; radii[1] = top; radii[2] = top; radii[3] = top;
        radii[4] = bottom; radii[5] = bottom; radii[6] = bottom; radii[7] = bottom;
    }

    private static int multAlpha(int color, float alpha) {
        int a = (int) (((color >>> 24) & 0xFF) * alpha);
        a = Math.max(0, Math.min(255, a));
        return (a << 24) | (color & 0x00FFFFFF);
    }
}
