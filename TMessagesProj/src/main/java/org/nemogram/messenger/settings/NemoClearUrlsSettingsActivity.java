package org.nemogram.messenger.settings;

import android.net.Uri;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.View.MeasureSpec;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.nemogram.messenger.NemoConfig;
import org.nemogram.messenger.helpers.ClearUrlsHelper;
import org.nemogram.messenger.helpers.PopupHelper;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BotWebViewVibrationEffect;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class NemoClearUrlsSettingsActivity extends BaseNemoSettingsActivity {

    private final int enableRow = rowId++;
    private final int onOpenRow = rowId++;
    private final int onSendRow = rowId++;
    private final int unwrapRow = rowId++;

    private final int addDomainRow = rowId++;
    private final int resetDomainsRow = rowId++;

    private final int updateRulesRow = rowId++;
    private final int updateIntervalRow = rowId++;

    private static final int[] UPDATE_INTERVAL_HOURS = {24, 72, 168, 336, 720, 0};

    private final ArrayList<String> domains = new ArrayList<>();
    private final ArrayList<Integer> domainRows = new ArrayList<>();

    private boolean updateInProgress;

    @Override
    public boolean onFragmentCreate() {
        super.onFragmentCreate();
        reloadLists(false);
        return true;
    }

    @Override
    public void onResume() {
        super.onResume();
        reloadLists(true);
        ClearUrlsHelper.preload();
        if (!updateInProgress && ClearUrlsHelper.shouldAutoUpdate()) {
            updateRules(false);
        }
    }

    private void reloadLists(boolean notify) {
        domains.clear();
        domainRows.clear();
        domains.addAll(NemoConfig.getClearUrlsExcludedDomainsSet());
        for (int i = 0; i < domains.size(); i++) {
            domainRows.add(rowId++);
        }

        if (notify && listView != null) {
            listView.adapter.update(false);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(LocaleController.getString(R.string.ClearUrls)));
        items.add(UItem.asCheck(enableRow, LocaleController.getString(R.string.ClearUrlsEnable), LocaleController.getString(R.string.ClearUrlsAbout)).slug("clearUrls").setChecked(NemoConfig.clearUrls));
        items.add(UItem.asCheck(onOpenRow, LocaleController.getString(R.string.ClearUrlsOnOpen)).slug("clearUrlsOnOpen").setChecked(NemoConfig.clearUrlsOnOpen).setEnabled(NemoConfig.clearUrls));
        items.add(UItem.asCheck(onSendRow, LocaleController.getString(R.string.ClearUrlsOnSend)).slug("clearUrlsOnSend").setChecked(NemoConfig.clearUrlsOnSend).setEnabled(NemoConfig.clearUrls));
        items.add(UItem.asCheck(unwrapRow, LocaleController.getString(R.string.ClearUrlsUnwrapRedirects), LocaleController.getString(R.string.ClearUrlsUnwrapRedirectsAbout)).slug("clearUrlsUnwrapRedirects").setChecked(NemoConfig.clearUrlsUnwrapRedirects).setEnabled(NemoConfig.clearUrls));
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ClearUrlsExcludedDomains)));
        items.add(TextSettingsCellFactory.of(addDomainRow, LocaleController.getString(R.string.ClearUrlsAddDomain)).slug("clearUrlsAddDomain").accent());
        for (int i = 0; i < domains.size(); i++) {
            items.add(TextSettingsCellFactory.of(domainRows.get(i), domains.get(i)).slug("clearUrlsDomain_" + i));
        }
        if (!domains.isEmpty()) {
            items.add(TextSettingsCellFactory.of(resetDomainsRow, LocaleController.getString(R.string.ClearUrlsResetDomains)).slug("clearUrlsResetDomains").red());
        }
        items.add(UItem.asShadow(null));

        items.add(UItem.asHeader(LocaleController.getString(R.string.ClearUrlsRules)));
        items.add(TextDetailSettingsCellFactory.of(updateRulesRow, LocaleController.getString(R.string.ClearUrlsUpdateRules), getRulesStatus()).slug("clearUrlsUpdateRules"));
        items.add(TextSettingsCellFactory.of(updateIntervalRow, LocaleController.getString(R.string.ClearUrlsUpdateInterval), getUpdateIntervalText()).slug("clearUrlsUpdateInterval"));
        items.add(UItem.asShadow(LocaleController.getString(R.string.ClearUrlsRulesAbout)));
    }

    private CharSequence getRulesStatus() {
        if (updateInProgress) {
            return LocaleController.getString(R.string.ClearUrlsRulesUpdating);
        }
        long updatedAt = ClearUrlsHelper.getRulesUpdatedAt();
        if (updatedAt <= 0 || !ClearUrlsHelper.hasDownloadedRules()) {
            return LocaleController.getString(R.string.ClearUrlsRulesNever);
        }
        return LocaleController.formatString(R.string.ClearUrlsRulesUpdated, LocaleController.formatDateTime(updatedAt / 1000, true));
    }

    private CharSequence getUpdateIntervalText() {
        return getUpdateIntervalText(NemoConfig.clearUrlsUpdateIntervalHours);
    }

    private CharSequence getUpdateIntervalText(int hours) {
        switch (hours) {
            case 24:
                return LocaleController.getString(R.string.ClearUrlsUpdateIntervalDaily);
            case 72:
                return LocaleController.getString(R.string.ClearUrlsUpdateInterval3Days);
            case 168:
                return LocaleController.getString(R.string.ClearUrlsUpdateIntervalWeekly);
            case 336:
                return LocaleController.getString(R.string.ClearUrlsUpdateInterval2Weeks);
            case 720:
                return LocaleController.getString(R.string.ClearUrlsUpdateIntervalMonthly);
            case 0:
                return LocaleController.getString(R.string.ClearUrlsUpdateIntervalNever);
            default:
                return LocaleController.formatPluralString("Days", Math.max(1, hours / 24));
        }
    }

    @Override
    protected void onItemClick(UItem item, View view, int position, float x, float y) {
        int id = item.id;
        if (id == enableRow) {
            NemoConfig.toggleClearUrls();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.clearUrls);
            }
            if (listView != null) {
                listView.adapter.update(false);
            }
            if (NemoConfig.clearUrls && !ClearUrlsHelper.hasDownloadedRules()) {
                updateRules(false);
            }
        } else if (id == onOpenRow) {
            if (!NemoConfig.clearUrls) {
                return;
            }
            NemoConfig.toggleClearUrlsOnOpen();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.clearUrlsOnOpen);
            }
        } else if (id == onSendRow) {
            if (!NemoConfig.clearUrls) {
                return;
            }
            NemoConfig.toggleClearUrlsOnSend();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.clearUrlsOnSend);
            }
        } else if (id == unwrapRow) {
            if (!NemoConfig.clearUrls) {
                return;
            }
            NemoConfig.toggleClearUrlsUnwrapRedirects();
            if (view instanceof TextCheckCell) {
                ((TextCheckCell) view).setChecked(NemoConfig.clearUrlsUnwrapRedirects);
            }
        } else if (id == addDomainRow) {
            showAddDomainDialog();
        } else if (id == resetDomainsRow) {
            showConfirm(LocaleController.getString(R.string.ClearUrlsResetDomains), LocaleController.getString(R.string.ClearUrlsResetDomainsConfirm), R.string.Reset, () -> {
                NemoConfig.saveClearUrlsExcludedDomains(new HashSet<>());
                reloadLists(true);
            });
        } else if (id == updateRulesRow) {
            updateRules(true);
        } else if (id == updateIntervalRow) {
            ArrayList<String> labels = new ArrayList<>();
            ArrayList<Integer> values = new ArrayList<>();
            for (int hours : UPDATE_INTERVAL_HOURS) {
                labels.add(String.valueOf(getUpdateIntervalText(hours)));
                values.add(hours);
            }
            int selected = values.indexOf(NemoConfig.clearUrlsUpdateIntervalHours);
            if (selected < 0) {
                selected = 2;
            }
            PopupHelper.show(labels, LocaleController.getString(R.string.ClearUrlsUpdateInterval), selected, getParentActivity(), view, i -> {
                NemoConfig.setClearUrlsUpdateIntervalHours(values.get(i));
                item.textValue = labels.get(i);
                listView.adapter.notifyItemChanged(position, PARTIAL);
            }, resourcesProvider);
        } else {
            int domainIndex = domainRows.indexOf(id);
            if (domainIndex >= 0) {
                showDeleteDomainDialog(domains.get(domainIndex));
            }
        }
    }

    @Override
    protected boolean onItemLongClick(UItem item, View view, int position, float x, float y) {
        int domainIndex = domainRows.indexOf(item.id);
        if (domainIndex >= 0) {
            showDeleteDomainDialog(domains.get(domainIndex));
            return true;
        }
        return false;
    }

    private void updateRules(boolean manual) {
        if (updateInProgress) {
            return;
        }
        updateInProgress = true;
        if (manual) {
            notifyItemChanged(updateRulesRow);
        }
        ClearUrlsHelper.updateRules((success, ruleCount, error) -> {
            updateInProgress = false;
            if (listView != null) {
                listView.adapter.update(false);
            }
            if (!manual || getParentActivity() == null) {
                return;
            }
            if (success) {
                BulletinFactory.of(this).createSuccessBulletin(LocaleController.formatString(R.string.ClearUrlsRulesUpdatedBulletin, ruleCount)).show();
            } else {
                BulletinFactory.of(this).createErrorBulletin(LocaleController.getString(R.string.ClearUrlsRulesUpdateFailed)).show();
            }
        });
    }

    private void showAddDomainDialog() {
        showInputDialog(LocaleController.getString(R.string.ClearUrlsAddDomain), LocaleController.getString(R.string.ClearUrlsAddDomainHint), value -> {
            String domain = normalizeDomain(value);
            if (domain == null) {
                return null;
            }
            Set<String> updated = new HashSet<>(NemoConfig.getClearUrlsExcludedDomainsSet());
            updated.add(domain);
            NemoConfig.saveClearUrlsExcludedDomains(updated);
            reloadLists(true);
            return domain;
        }, R.string.ClearUrlsInvalidDomain);
    }

    private interface InputTransformer {
        String apply(String value);
    }

    private void showInputDialog(CharSequence title, CharSequence hint, InputTransformer transformer, int errorString) {
        var context = getParentActivity();
        if (context == null) {
            return;
        }
        var builder = new AlertDialog.Builder(context, resourcesProvider);
        builder.setTitle(title);
        builder.setCustomViewOffset(0);

        var container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);

        var editText = new EditTextBoldCursor(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(AndroidUtilities.dp(64), MeasureSpec.EXACTLY));
            }
        };
        editText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 18);
        editText.setInputType(InputType.TYPE_CLASS_TEXT);
        editText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        editText.setFilters(new InputFilter[]{new InputFilter.LengthFilter(300)});
        editText.setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        editText.setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider));
        editText.setHintText(hint);
        editText.setHintColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
        editText.setHeaderHintColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader, resourcesProvider));
        editText.setSingleLine(true);
        editText.setFocusable(true);
        editText.setTransformHintToHeader(true);
        editText.setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourcesProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourcesProvider)
        );
        editText.setBackground(null);
        editText.setPadding(0, 0, 0, 0);
        container.addView(editText, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 36, 0, 24, 12, 24, 0));

        builder.setView(container);
        builder.setPositiveButton(LocaleController.getString(R.string.Add), null);
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        var dialog = builder.create();
        dialog.setOnShowListener(d -> {
            editText.requestFocus();
            var button = (TextView) dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (button == null) {
                return;
            }
            button.setOnClickListener(v -> {
                String result = transformer.apply(editText.getText().toString());
                if (TextUtils.isEmpty(result)) {
                    AndroidUtilities.shakeViewSpring(editText, -6);
                    BotWebViewVibrationEffect.APP_ERROR.vibrate();
                    editText.setError(LocaleController.getString(errorString));
                    return;
                }
                dialog.dismiss();
            });
        });
        showDialog(dialog);
    }

    private void showDeleteDomainDialog(String domain) {
        showConfirm(LocaleController.getString(R.string.ClearUrlsDeleteDomainTitle),
                LocaleController.formatString(R.string.ClearUrlsDeleteDomainMessage, domain), R.string.Delete, () -> {
                    Set<String> updated = new HashSet<>(NemoConfig.getClearUrlsExcludedDomainsSet());
                    updated.remove(domain);
                    NemoConfig.saveClearUrlsExcludedDomains(updated);
                    reloadLists(true);
                });
    }

    private void showConfirm(CharSequence title, CharSequence message, int positiveButton, Runnable action) {
        var builder = new AlertDialog.Builder(getParentActivity(), resourcesProvider);
        builder.setTitle(title);
        builder.setMessage(message);
        builder.setPositiveButton(LocaleController.getString(positiveButton), (dialog, which) -> action.run());
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        showDialog(builder.create());
    }

    private static String normalizeDomain(String input) {
        String value = input.trim().toLowerCase(Locale.US);
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("*.")) {
            value = value.substring(2);
        }
        if (value.contains("://")) {
            try {
                String host = Uri.parse(value).getHost();
                value = host != null ? host : "";
            } catch (Throwable t) {
                return null;
            }
        } else {
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c == '/' || c == '?' || c == '#') {
                    value = value.substring(0, i);
                    break;
                }
            }
            int colon = value.lastIndexOf(':');
            if (colon > 0 && value.indexOf(':') == colon) {
                value = value.substring(0, colon);
            }
        }
        while (value.startsWith(".") || value.endsWith(".")) {
            value = value.startsWith(".") ? value.substring(1) : value.substring(0, value.length() - 1);
        }
        if (value.isEmpty() || !value.contains(".") || value.contains(" ")) {
            return null;
        }
        return value;
    }

    @Override
    protected String getActionBarTitle() {
        return LocaleController.getString(R.string.ClearUrls);
    }

    @Override
    protected String getKey() {
        return "cu";
    }
}
