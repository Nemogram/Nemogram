package org.nemogram.messenger.settings;

import android.view.View;

import org.nemogram.messenger.NemoConfig;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Cells.TextCheckbox2Cell;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

public class NemoMessageMenuSettingsActivity extends BaseNemoSettingsActivity {

    static final String SLUG = "messageMenu";

    private record Option(String slug, int title, BooleanSupplier checked, Runnable toggle) {}

    private static final Option[] OPTIONS = {
            new Option("showDeleteDownloadedFile", R.string.DeleteDownloadedFile, () -> NemoConfig.showDeleteDownloadedFile, NemoConfig::toggleShowDeleteDownloadedFile),
            new Option("showNoQuoteForward", R.string.NoQuoteForward, () -> NemoConfig.showNoQuoteForward, NemoConfig::toggleShowNoQuoteForward),
            new Option("showAddToSavedMessages", R.string.AddToSavedMessages, () -> NemoConfig.showAddToSavedMessages, NemoConfig::toggleShowAddToSavedMessages),
            new Option("showRepeat", R.string.Repeat, () -> NemoConfig.showRepeat, NemoConfig::toggleShowRepeat),
            new Option("showTranslate", R.string.TranslateMessage, () -> NemoConfig.showTranslate, NemoConfig::toggleShowTranslate),
            new Option("showReport", R.string.ReportChat, () -> NemoConfig.showReport, NemoConfig::toggleShowReport),
            new Option("showMessageDetails", R.string.MessageDetails, () -> NemoConfig.showMessageDetails, NemoConfig::toggleShowMessageDetails),
            new Option("showCopyPhoto", R.string.CopyPhoto, () -> NemoConfig.showCopyPhoto, NemoConfig::toggleShowCopyPhoto),
            new Option("showSetReminder", R.string.SetReminder, () -> NemoConfig.showSetReminder, NemoConfig::toggleShowSetReminder),
            new Option("showQrCode", R.string.QrCode, () -> NemoConfig.showQrCode, NemoConfig::toggleShowQrCode),
            new Option("showOpenIn", R.string.OpenInExternalApp, () -> NemoConfig.showOpenIn, NemoConfig::toggleShowOpenIn)
    };

    public static boolean hasRow(String slug) {
        for (var option : OPTIONS) {
            if (option.slug.equals(slug)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        for (int i = 0; i < OPTIONS.length; i++) {
            var option = OPTIONS[i];
            var item = TextCheckbox2CellFactory.of(i + 1, LocaleController.getString(option.title))
                    .slug(option.slug).setChecked(option.checked.getAsBoolean());
            item.object = option;
            items.add(item);
        }
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        if (item.object instanceof Option option && view instanceof TextCheckbox2Cell cell) {
            option.toggle.run();
            item.setChecked(option.checked.getAsBoolean());
            cell.setChecked(item.checked);
        }
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.MessageMenu);
    }

    @Override
    protected String getKey() {
        return "mm";
    }
}
