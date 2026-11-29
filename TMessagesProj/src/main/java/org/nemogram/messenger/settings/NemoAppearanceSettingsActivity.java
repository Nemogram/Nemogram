package org.nemogram.messenger.settings;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.FragmentFloatingButton;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SeekBarView;
import org.telegram.ui.Components.Switch;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.util.ArrayList;

import org.nemogram.messenger.NemoConfig;
import org.nemogram.messenger.helpers.EmojiHelper;
import org.nemogram.messenger.helpers.PopupHelper;
import org.nemogram.messenger.settings.cells.EmojiSetCell;
import org.nemogram.messenger.settings.cells.ControlsStyleCell;
import org.nemogram.messenger.settings.cells.IconShapeCell;
import org.nemogram.messenger.settings.cells.InputPanelStyleCell;
import org.nemogram.messenger.settings.cells.ChatTopBarStyleCell;

public class NemoAppearanceSettingsActivity extends BaseNemoSettingsActivity implements NotificationCenter.NotificationCenterDelegate {

    private final int emojiSetsRow = rowId++;
    private final int predictiveBackAnimationRow = rowId++;
    private final int formatTimeWithSecondsRow = rowId++;
    private final int disableNumberRoundingRow = rowId++;
    private final int hideBottomNavigationBarRow = rowId++;
    private final int disableGooeyAvatarAnimationRow = rowId++;
    private final int searchBarStyleRow = rowId++;

    private final int chatTopBarStyleHeaderRow = rowId++;
    private final int chatTopBarStyleRow = rowId++;
    private final int chatTopBarStyleShadowRow = rowId++;

    private final int inputPanelStyleHeaderRow = rowId++;
    private final int inputPanelStyleRow = rowId++;
    private final int inputPanelStyleShadowRow = rowId++;

    private final int hideStoriesRow = rowId++;
    private final int mediaPreviewRow = rowId++;
    private final int miniSenderAvatarRow = rowId++;
    private final int dialogsMenuSettingsRow = rowId++;

    private final int hideAllTabRow = rowId++;
    private final int hideFolderUnreadBadgeRow = rowId++;
    private final int tabsTitleTypeRow = rowId++;
    private final int tabsPositionRow = rowId++;

    private final int strokeOnViewsRow = rowId++;
    private final int md3SectionsHeaderRow = rowId++;
    private final int md3SectionsStyleRow = rowId++;
    private final int controlsStyleHeaderRow = rowId++;
    private final int controlsStyleRow = rowId++;
    private final int controlsStyleShadowRow = rowId++;
    private final int iconShapeHeaderRow = rowId++;
    private final int iconShapeRow = rowId++;
    private final int iconShapeShadowRow = rowId++;

    private InputPanelStyleCell inputPanelStyleCell;
    private ChatTopBarStyleCell chatTopBarStyleCell;
    private IconShapeCell iconShapeCell;
    private ControlsStyleCell controlsStyleCell;
    private boolean sectionsStyleChanging;

    @Override
    public boolean onFragmentCreate() {
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.emojiLoaded);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.emojiLoaded);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.emojiLoaded && listView != null) {
            notifyItemChanged(emojiSetsRow, PARTIAL);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(LocaleController.getString(R.string.ChangeChannelNameColor2)));
        items.add(EmojiSetCellFactory.of(emojiSetsRow, LocaleController.getString(R.string.EmojiSets)).slug("emojiSets"));
        items.add(UItem.asCheck(predictiveBackAnimationRow, LocaleController.getString(R.string.PredictiveBackAnimation)).slug("predictiveBackAnimation").setChecked(NemoConfig.predictiveBackAnimation));
        items.add(UItem.asCheck(formatTimeWithSecondsRow, LocaleController.getString(R.string.FormatWithSeconds)).slug("formatTimeWithSeconds").setChecked(NemoConfig.formatTimeWithSeconds));
        items.add(UItem.asCheck(disableNumberRoundingRow, LocaleController.getString(R.string.DisableNumberRounding), "4.8K -> 4777").slug("disableNumberRounding").setChecked(NemoConfig.disableNumberRounding));
        items.add(UItem.asCheck(hideBottomNavigationBarRow, LocaleController.getString(R.string.HideBottomNavigationBar)).setChecked(NemoConfig.hideBottomNavigationBar).slug("hideBottomNavigationBar"));
        items.add(UItem.asCheck(disableGooeyAvatarAnimationRow, LocaleController.getString(R.string.DisableGooeyAvatarAnimation)).setChecked(NemoConfig.disableGooeyAvatarAnimation).slug("disableGooeyAvatarAnimation"));
        items.add(TextSettingsCellFactory.of(searchBarStyleRow,
                LocaleController.getString(R.string.SearchBarStyle),
                LocaleController.getString(NemoConfig.searchBarStyle == NemoConfig.SEARCH_BAR_COMPACT
                        ? R.string.SearchBarStyleCompact
                        : NemoConfig.searchBarStyle == NemoConfig.SEARCH_BAR_MATERIAL
                        ? R.string.SearchBarStyleMaterial
                        : R.string.SearchBarStyleNormal)
        ).slug("searchBarStyle"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(chatTopBarStyleHeaderRow, LocaleController.getString(R.string.ChatTopBarStyle)));
        if (getContext() != null) {
            if (chatTopBarStyleCell == null) {
                chatTopBarStyleCell = new ChatTopBarStyleCell(getContext(), resourcesProvider) {
                    @Override
                    protected void onStyleSelected(int style) {
                        if (style == NemoConfig.getChatActionBarStyle()) {
                            return;
                        }
                        NemoConfig.setChatActionBarStyle(style);
                        if (parentLayout != null) {
                            parentLayout.rebuildAllFragmentViews(false, false);
                        }
                    }
                };
            }
            chatTopBarStyleCell.updateSelection();
            items.add(UItem.asCustom(chatTopBarStyleRow, chatTopBarStyleCell));
        }
        items.add(UItem.asShadow(chatTopBarStyleShadowRow, null));

        items.add(UItem.asHeader(inputPanelStyleHeaderRow, LocaleController.getString(R.string.InputPanelStyle)));
        if (getContext() != null) {
            if (inputPanelStyleCell == null) {
                inputPanelStyleCell = new InputPanelStyleCell(getContext(), resourcesProvider) {
                    @Override
                    protected void onStyleSelected(boolean legacy) {
                        if (legacy == NemoConfig.legacyInputPanel) {
                            return;
                        }
                        NemoConfig.toggleLegacyInputPanel();
                    }
                };
            }
            inputPanelStyleCell.updateSelection(false);
            items.add(UItem.asCustom(inputPanelStyleRow, inputPanelStyleCell));
        }
        items.add(UItem.asShadow(inputPanelStyleShadowRow, null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.SavedDialogsTab)));
        items.add(UItem.asCheck(hideStoriesRow, LocaleController.getString(R.string.HideStories)).slug("hideStories").setChecked(NemoConfig.hideStories));
        items.add(UItem.asCheck(mediaPreviewRow, LocaleController.getString(R.string.MediaPreview)).slug("mediaPreview").setChecked(NemoConfig.mediaPreview));
        items.add(UItem.asCheck(miniSenderAvatarRow, LocaleController.getString(R.string.MiniSenderAvatar)).slug("miniSenderAvatar").setChecked(NemoConfig.miniSenderAvatar));
        items.add(UItem.asButton(dialogsMenuSettingsRow, R.drawable.msg_list, LocaleController.getString(R.string.DialogsMenuSettings)).slug("dialogsMenuSettings"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.Filters)));
        items.add(UItem.asCheck(hideAllTabRow, LocaleController.getString(R.string.HideAllTab)).slug("hideAllTab").setChecked(NemoConfig.hideAllTab));
        items.add(UItem.asCheck(hideFolderUnreadBadgeRow, LocaleController.getString(R.string.HideFolderUnreadBadge)).slug("hideFolderUnreadBadge").setChecked(NemoConfig.hideFolderUnreadBadge));
        items.add(TextSettingsCellFactory.of(tabsTitleTypeRow, LocaleController.getString(R.string.TabTitleType), switch (NemoConfig.tabsTitleType) {
            case NemoConfig.TITLE_TYPE_TEXT ->
                    LocaleController.getString(R.string.TabTitleTypeText);
            case NemoConfig.TITLE_TYPE_ICON ->
                    LocaleController.getString(R.string.TabTitleTypeIcon);
            default -> LocaleController.getString(R.string.TabTitleTypeMix);
        }).slug("tabsTitleType"));
        items.add(TextSettingsCellFactory.of(tabsPositionRow, LocaleController.getString(R.string.TabsPosition), LocaleController.getString(NemoConfig.bottomFilterTabs ? R.string.TabsPositionBottom : R.string.TabsPositionTop)).slug("tabsPosition"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.LiteOptionsBlur2)));
        items.add(UItem.asCheck(strokeOnViewsRow, LocaleController.getString(R.string.StrokeOnViews)).setChecked(NemoConfig.strokeOnViews).slug("strokeOnViews"));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(md3SectionsHeaderRow, LocaleController.getString(R.string.Sections)));
        items.add(UItem.asCheck(md3SectionsStyleRow, LocaleController.getString(R.string.MD3SectionsStyle)).setChecked(NemoConfig.md3SectionsStyle).slug("md3SectionsStyle"));
        items.add(UItem.asShadow(LocaleController.getString(R.string.MD3SectionsStyleDesc)));

        items.add(UItem.asHeader(controlsStyleHeaderRow, LocaleController.getString(R.string.ControlsStyle)));
        if (getContext() != null) {
            if (controlsStyleCell == null) {
                controlsStyleCell = new ControlsStyleCell(getContext(), resourcesProvider) {
                    @Override
                    protected void onStyleSelected(int style) {
                        refreshControls();
                    }
                };
            }
            controlsStyleCell.updateSelection(false);
            items.add(UItem.asCustom(controlsStyleRow, controlsStyleCell));
        }
        items.add(UItem.asShadow(controlsStyleShadowRow, LocaleController.getString(R.string.ControlsStyleDesc)));

        items.add(UItem.asHeader(iconShapeHeaderRow, LocaleController.getString(R.string.SettingsIcons)));
        if (getContext() != null) {
            if (iconShapeCell == null) {
                iconShapeCell = new IconShapeCell(getContext(), resourcesProvider);
            }
            items.add(UItem.asCustom(iconShapeRow, iconShapeCell));
        }
        items.add(UItem.asShadow(iconShapeShadowRow, null));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        var id = item.id;
        if (id == emojiSetsRow) {
            presentFragment(new NemoEmojiSettingsActivity());
        } else if (id == dialogsMenuSettingsRow) {
            presentFragment(new DialogsMenuSettingsActivity());
        } else if (id == disableNumberRoundingRow) {
            NemoConfig.toggleDisableNumberRounding();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.disableNumberRounding);
            }
        } else if (id == mediaPreviewRow) {
            NemoConfig.toggleMediaPreview();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.mediaPreview);
            }
        } else if (id == hideStoriesRow) {
            NemoConfig.toggleHideStories();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.hideStories);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.storiesEnabledUpdate);
        } else if (id == formatTimeWithSecondsRow) {
            NemoConfig.toggleFormatTimeWithSeconds();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.formatTimeWithSeconds);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == hideAllTabRow) {
            NemoConfig.toggleHideAllTab();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.hideAllTab);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
            getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged);
        } else if (id == hideFolderUnreadBadgeRow) {
            NemoConfig.toggleHideFolderUnreadBadge();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.hideFolderUnreadBadge);
            }
            getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
        } else if (id == tabsTitleTypeRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            ArrayList<Integer> types = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeText));
            types.add(NemoConfig.TITLE_TYPE_TEXT);
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeIcon));
            types.add(NemoConfig.TITLE_TYPE_ICON);
            arrayList.add(LocaleController.getString(R.string.TabTitleTypeMix));
            types.add(NemoConfig.TITLE_TYPE_MIX);
            PopupHelper.show(arrayList, LocaleController.getString(R.string.TabTitleType), types.indexOf(NemoConfig.tabsTitleType), getParentActivity(), view, i -> {
                NemoConfig.setTabsTitleType(types.get(i));
                item.textValue = arrayList.get(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                getNotificationCenter().postNotificationName(NotificationCenter.dialogFiltersUpdated);
            }, resourcesProvider);
        } else if (id == predictiveBackAnimationRow) {
            NemoConfig.togglePredictiveBackAnimation();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.predictiveBackAnimation);
            }
            showRestartBulletin();
        } else if (id == hideBottomNavigationBarRow) {
            NemoConfig.toggleHideBottomNavigationBar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.hideBottomNavigationBar);
            }
            parentLayout.rebuildAllFragmentViews(false, false);
        } else if (id == disableGooeyAvatarAnimationRow) {
            NemoConfig.toggleDisableGooeyAvatarAnimation();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.disableGooeyAvatarAnimation);
            }
        } else if (id == md3SectionsStyleRow) {
            changeSectionsStyle();
        } else if (id == tabsPositionRow) {
            ArrayList<String> arrayList = new ArrayList<>();
            arrayList.add(LocaleController.getString(R.string.TabsPositionTop));
            arrayList.add(LocaleController.getString(R.string.TabsPositionBottom));
            PopupHelper.show(arrayList, LocaleController.getString(R.string.TabsPosition), NemoConfig.bottomFilterTabs ? 1 : 0, getParentActivity(), view, i -> {
                NemoConfig.setBottomFilterTabs(i == 1);
                item.textValue = arrayList.get(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
                parentLayout.rebuildAllFragmentViews(false, false);
            }, resourcesProvider);
        } else if (id == strokeOnViewsRow) {
            NemoConfig.toggleStrokeOnViews();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.strokeOnViews);
            }
        } else if (id == searchBarStyleRow) {
            presentFragment(new NemoSearchBarStyleActivity());
        } else if (id == miniSenderAvatarRow) {
            NemoConfig.toggleMiniSenderAvatar();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.miniSenderAvatar);
            }
        }
    }

    private void changeSectionsStyle() {
        if (sectionsStyleChanging || listView == null) {
            return;
        }
        sectionsStyleChanging = true;
        listView.animate().cancel();
        listView.animate()
                .alpha(0.35f)
                .setDuration(110)
                .setInterpolator(CubicBezierInterpolator.EASE_IN)
                .withEndAction(() -> {
                    NemoConfig.toggleMd3SectionsStyle();
                    if (parentLayout != null) {
                        parentLayout.rebuildAllFragmentViews(false, false);
                    }
                    if (listView != null) {
                        listView.adapter.update(false);
                        listView.invalidateItemDecorations();
                        listView.animate()
                                .alpha(1f)
                                .setDuration(170)
                                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                                .withEndAction(() -> sectionsStyleChanging = false)
                                .start();
                    } else {
                        sectionsStyleChanging = false;
                    }
                })
                .start();
    }

    /** Switch / SeekBarView read the style in onDraw, so a plain invalidate of every instance is enough. */
    private void refreshControls() {
        if (parentLayout == null) {
            return;
        }
        for (BaseFragment fragment : parentLayout.getFragmentStack()) {
            invalidateControls(fragment.getFragmentView());
        }
    }

    private static void invalidateControls(View view) {
        if (view == null) {
            return;
        }
        if (view instanceof Switch || view instanceof SeekBarView) {
            view.invalidate();
        }
        if (view instanceof FragmentFloatingButton) {
            ((FragmentFloatingButton) view).refreshFabStyle();
        }
        if (view instanceof org.telegram.ui.Components.glass.GlassTabView) {
            ((org.telegram.ui.Components.glass.GlassTabView) view).applyMd3TabStyle();
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                invalidateControls(group.getChildAt(i));
            }
        }
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.ChangeChannelNameColor2);
    }

    @Override
    protected String getKey() {
        return "a";
    }

    private static class EmojiSetCellFactory extends UItem.UItemFactory<EmojiSetCell> {
        static {
            setup(new EmojiSetCellFactory());
        }

        @Override
        public EmojiSetCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new EmojiSetCell(context, false, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            var cell = (EmojiSetCell) view;
            var pack = cell.getPack();
            var newPack = EmojiHelper.getInstance().getCurrentEmojiPackInfo();
            cell.setData(newPack, pack != null && !pack.getPackId().equals(newPack.getPackId()), divider);
        }

        public static UItem of(int id, String title) {
            var item = UItem.ofFactory(EmojiSetCellFactory.class);
            item.id = id;
            item.text = title;
            return item;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        listView.adapter.updateWithoutNotify();
        notifyItemChanged(searchBarStyleRow);
    }
}
