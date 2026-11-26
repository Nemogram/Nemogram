package org.nemogram.messenger.export;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

import java.io.File;
import java.util.ArrayList;

public class ExportSettingsDialog extends BottomSheet {

    private static final String[] MSG_LABELS = {"No limit", "500", "1 000", "5 000", "10 000"};
    private static final String[] MEDIA_LABELS = {"No limit", "50 MB", "200 MB", "500 MB", "1 GB"};

    private static final int ID_PHOTOS = 1;
    private static final int ID_VIDEOS = 2;
    private static final int ID_FILES = 3;
    private static final int ID_VOICE = 4;
    private static final int ID_MUSIC = 5;
    private static final int ID_HTML = 6;
    private static final int ID_JSON = 7;
    private static final int ID_MSG_LIMIT = 8;
    private static final int ID_MEDIA_LIMIT = 9;

    private final ExportSettings settings = new ExportSettings();
    private final long dialogId;
    private TextView progressText;
    private LinearLayout progressLayout;
    private TextView startBtn;
    private UniversalRecyclerView listView;
    private boolean exporting;

    public ExportSettingsDialog(Context context, long dialogId, Theme.ResourcesProvider resourcesProvider) {
        super(context, false, resourcesProvider);
        this.dialogId = dialogId;
        setBackgroundColorKey(Theme.key_windowBackgroundGray);
        buildUI(context);
    }

    private void buildUI(Context context) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(context);
        title.setText(LocaleController.getString(R.string.ExportChat));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM));
        title.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        title.setPadding(AndroidUtilities.dp(23), AndroidUtilities.dp(16), AndroidUtilities.dp(23), AndroidUtilities.dp(8));
        root.addView(title, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        listView = new UniversalRecyclerView(
                context,
                UserConfig.selectedAccount,
                0,
                false,
                this::fillItems,
                this::onItemClick,
                null,
                resourcesProvider
        ) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                final int available = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED
                        ? Integer.MAX_VALUE
                        : MeasureSpec.getSize(heightMeasureSpec);
                final int maxHeight = Math.min(available,
                        AndroidUtilities.displaySize.y - AndroidUtilities.dp(220));
                super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(Math.max(0, maxHeight), MeasureSpec.AT_MOST));
            }
        };
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        listView.setClipToPadding(false);
        root.addView(listView, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        progressLayout = new LinearLayout(context);
        progressLayout.setOrientation(LinearLayout.VERTICAL);
        progressLayout.setVisibility(View.GONE);
        progressLayout.setPadding(AndroidUtilities.dp(20), AndroidUtilities.dp(8),
                AndroidUtilities.dp(20), AndroidUtilities.dp(4));

        ProgressBar bar = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        progressLayout.addView(bar,
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 4, 0, 0, 0, 6));

        progressText = new TextView(context);
        progressText.setTextColor(Theme.getColor(
                Theme.key_windowBackgroundWhiteGrayText, resourcesProvider));
        progressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        progressLayout.addView(progressText);
        root.addView(progressLayout,
                LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        startBtn = new TextView(context);
        startBtn.setText(LocaleController.getString(R.string.ExportChatStart));
        startBtn.setTextColor(Theme.getColor(Theme.key_featuredStickers_buttonText, resourcesProvider));
        startBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        startBtn.setTypeface(AndroidUtilities.getTypeface(AndroidUtilities.TYPEFACE_ROBOTO_MEDIUM));
        startBtn.setGravity(android.view.Gravity.CENTER);
        startBtn.setBackground(Theme.createSimpleSelectorRoundRectDrawable(
                AndroidUtilities.dp(24),
                Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider),
                Theme.getColor(Theme.key_featuredStickers_addButtonPressed, resourcesProvider)
        ));
        startBtn.setOnClickListener(v -> {
            if (exporting) {
                cancelExport();
            } else {
                startExport();
            }
        });
        root.addView(startBtn, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT, 48,
                android.view.Gravity.BOTTOM,
                16, 12, 16, 16
        ));

        setCustomView(root);
    }

    private void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(LocaleController.getString(R.string.ExportChatInclude)));
        items.add(UItem.asRoundCheckbox(ID_PHOTOS, LocaleController.getString(R.string.ExportChatPhotos)).setChecked(settings.includePhotos));
        items.add(UItem.asRoundCheckbox(ID_VIDEOS, LocaleController.getString(R.string.ExportChatVideos)).setChecked(settings.includeVideos));
        items.add(UItem.asRoundCheckbox(ID_FILES, LocaleController.getString(R.string.ExportChatFiles)).setChecked(settings.includeFiles));
        items.add(UItem.asRoundCheckbox(ID_VOICE, LocaleController.getString(R.string.ExportChatVoice)).setChecked(settings.includeVoice));
        items.add(UItem.asRoundCheckbox(ID_MUSIC, LocaleController.getString(R.string.ExportChatMusic)).setChecked(settings.includeMusic));

        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ExportChatFormat)));
        items.add(UItem.asRadio(ID_HTML, LocaleController.getString(R.string.ExportChatFormatHtml)).setChecked(settings.format == ExportSettings.Format.HTML));
        items.add(UItem.asRadio(ID_JSON, LocaleController.getString(R.string.ExportChatFormatJson)).setChecked(settings.format == ExportSettings.Format.JSON));

        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ExportChatLimits)));
        items.add(UItem.asButton(ID_MSG_LIMIT,
                LocaleController.getString(R.string.ExportChatMessageLimit),
                MSG_LABELS[getSelectedMsgIndex()]));
        items.add(UItem.asButton(ID_MEDIA_LIMIT,
                LocaleController.getString(R.string.ExportChatMediaLimit),
                MEDIA_LABELS[getSelectedMediaIndex()]));
    }

    private void onItemClick(UItem item, View view, int position, float x, float y) {
        if (exporting) {
            return;
        }
        if (item.id == ID_PHOTOS) {
            settings.includePhotos = !settings.includePhotos;
            listView.adapter.update(true);
        } else if (item.id == ID_VIDEOS) {
            settings.includeVideos = !settings.includeVideos;
            listView.adapter.update(true);
        } else if (item.id == ID_FILES) {
            settings.includeFiles = !settings.includeFiles;
            listView.adapter.update(true);
        } else if (item.id == ID_VOICE) {
            settings.includeVoice = !settings.includeVoice;
            listView.adapter.update(true);
        } else if (item.id == ID_MUSIC) {
            settings.includeMusic = !settings.includeMusic;
            listView.adapter.update(true);
        } else if (item.id == ID_HTML) {
            settings.format = ExportSettings.Format.HTML;
            listView.adapter.update(true);
        } else if (item.id == ID_JSON) {
            settings.format = ExportSettings.Format.JSON;
            listView.adapter.update(true);
        } else if (item.id == ID_MSG_LIMIT) {
            showPicker(
                    LocaleController.getString(R.string.ExportChatMessageLimit),
                    MSG_LABELS, getSelectedMsgIndex(),
                    idx -> {
                        settings.maxMessages = ExportSettings.MESSAGE_LIMITS[idx];
                        listView.adapter.update(true);
                    });
        } else if (item.id == ID_MEDIA_LIMIT) {
            showPicker(
                    LocaleController.getString(R.string.ExportChatMediaLimit),
                    MEDIA_LABELS, getSelectedMediaIndex(),
                    idx -> {
                        settings.maxMediaBytes = ExportSettings.MEDIA_LIMITS[idx];
                        listView.adapter.update(true);
                    });
        }
    }

    private void showPicker(String title, String[] labels, int currentIdx, PickerCallback cb) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext(), resourcesProvider);
        builder.setTitle(title);

        LinearLayout ll = new LinearLayout(getContext());
        ll.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            RadioColorCell cell = new RadioColorCell(getContext(), resourcesProvider);
            cell.setPadding(AndroidUtilities.dp(4), 0, AndroidUtilities.dp(4), 0);
            cell.setTextAndValue(labels[i], idx == currentIdx);
            cell.setOnClickListener(v -> {
                cb.onPicked(idx);
                builder.getDismissRunnable().run();
            });
            ll.addView(cell);
        }

        builder.setView(ll);
        builder.show();
    }

    private int getSelectedMsgIndex() {
        for (int i = 0; i < ExportSettings.MESSAGE_LIMITS.length; i++) {
            if (ExportSettings.MESSAGE_LIMITS[i] == settings.maxMessages) return i;
        }
        return 0;
    }

    private int getSelectedMediaIndex() {
        for (int i = 0; i < ExportSettings.MEDIA_LIMITS.length; i++) {
            if (ExportSettings.MEDIA_LIMITS[i] == settings.maxMediaBytes) return i;
        }
        return 0;
    }

    private void startExport() {
        final ChatExportManager manager = ChatExportManager.getInstance();
        if (manager.isRunning()) {
            Toast.makeText(getContext(),
                    LocaleController.getString(R.string.ExportChatAlreadyRunning),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        exporting = true;
        progressLayout.setVisibility(View.VISIBLE);
        progressText.setText(LocaleController.getString(R.string.ExportChatPreparing));
        startBtn.setText(LocaleController.getString(R.string.Cancel));
        startBtn.setEnabled(true);
        startBtn.setAlpha(1f);
        listView.setAlpha(0.5f);
        setCanDismissWithSwipe(false);
        setCancelable(false);

        boolean started = manager.startExport(dialogId, settings,
                new ChatExportManager.ExportListener() {
                    @Override
                    public void onProgress(int count) {
                        progressText.setText(LocaleController.formatString(
                                R.string.ExportChatProgress, count));
                    }

                    @Override
                    public void onDone(File outputFile) {
                        dismiss();
                        shareFile(outputFile);
                    }

                    @Override
                    public void onError(Exception e) {
                        resetUi();
                        Toast.makeText(getContext(),
                                LocaleController.formatString(R.string.ExportChatError,
                                        e.getMessage()),
                                Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onCancelled() {
                        resetUi();
                    }
                });
        if (!started) {
            resetUi();
        }
    }

    private void cancelExport() {
        ChatExportManager.getInstance().cancel();
        startBtn.setEnabled(false);
        startBtn.setAlpha(0.5f);
        progressText.setText(LocaleController.getString(R.string.ExportChatCancelling));
    }

    private void resetUi() {
        exporting = false;
        progressLayout.setVisibility(View.GONE);
        startBtn.setText(LocaleController.getString(R.string.ExportChatStart));
        startBtn.setEnabled(true);
        startBtn.setAlpha(1f);
        listView.setAlpha(1f);
        setCanDismissWithSwipe(true);
        setCancelable(true);
    }

    private void shareFile(File file) {
        try {
            Uri uri = FileProvider.getUriForFile(
                    ApplicationLoader.applicationContext,
                    ApplicationLoader.applicationContext.getPackageName() + ".provider",
                    file);
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("application/zip");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(intent,
                    LocaleController.getString(R.string.ExportChat));
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ApplicationLoader.applicationContext.startActivity(chooser);
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private interface PickerCallback {
        void onPicked(int index);
    }
}