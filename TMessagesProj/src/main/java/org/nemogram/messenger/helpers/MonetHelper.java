package org.nemogram.messenger.helpers;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.Build;
import android.os.PatternMatcher;
import android.util.SparseIntArray;

import androidx.annotation.RequiresApi;
import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.ui.ActionBar.OKLCH;
import org.telegram.ui.ActionBar.Theme;

import java.util.Locale;

@RequiresApi(api = Build.VERSION_CODES.S)
public class MonetHelper {
    private static final SparseIntArray IDS = new SparseIntArray() {{
        put(1_1_0000, android.R.color.system_accent1_0);
        put(1_1_0010, android.R.color.system_accent1_10);
        put(1_1_0050, android.R.color.system_accent1_50);
        put(1_1_0100, android.R.color.system_accent1_100);
        put(1_1_0200, android.R.color.system_accent1_200);
        put(1_1_0300, android.R.color.system_accent1_300);
        put(1_1_0400, android.R.color.system_accent1_400);
        put(1_1_0500, android.R.color.system_accent1_500);
        put(1_1_0600, android.R.color.system_accent1_600);
        put(1_1_0700, android.R.color.system_accent1_700);
        put(1_1_0800, android.R.color.system_accent1_800);
        put(1_1_0900, android.R.color.system_accent1_900);
        put(1_1_1000, android.R.color.system_accent1_1000);
        put(1_2_0000, android.R.color.system_accent2_0);
        put(1_2_0010, android.R.color.system_accent2_10);
        put(1_2_0050, android.R.color.system_accent2_50);
        put(1_2_0100, android.R.color.system_accent2_100);
        put(1_2_0200, android.R.color.system_accent2_200);
        put(1_2_0300, android.R.color.system_accent2_300);
        put(1_2_0400, android.R.color.system_accent2_400);
        put(1_2_0500, android.R.color.system_accent2_500);
        put(1_2_0600, android.R.color.system_accent2_600);
        put(1_2_0700, android.R.color.system_accent2_700);
        put(1_2_0800, android.R.color.system_accent2_800);
        put(1_2_0900, android.R.color.system_accent2_900);
        put(1_2_1000, android.R.color.system_accent2_1000);
        put(1_3_0000, android.R.color.system_accent3_0);
        put(1_3_0010, android.R.color.system_accent3_10);
        put(1_3_0050, android.R.color.system_accent3_50);
        put(1_3_0100, android.R.color.system_accent3_100);
        put(1_3_0200, android.R.color.system_accent3_200);
        put(1_3_0300, android.R.color.system_accent3_300);
        put(1_3_0400, android.R.color.system_accent3_400);
        put(1_3_0500, android.R.color.system_accent3_500);
        put(1_3_0600, android.R.color.system_accent3_600);
        put(1_3_0700, android.R.color.system_accent3_700);
        put(1_3_0800, android.R.color.system_accent3_800);
        put(1_3_0900, android.R.color.system_accent3_900);
        put(1_3_1000, android.R.color.system_accent3_1000);
        put(2_1_0000, android.R.color.system_neutral1_0);
        put(2_1_0010, android.R.color.system_neutral1_10);
        put(2_1_0050, android.R.color.system_neutral1_50);
        put(2_1_0100, android.R.color.system_neutral1_100);
        put(2_1_0200, android.R.color.system_neutral1_200);
        put(2_1_0300, android.R.color.system_neutral1_300);
        put(2_1_0400, android.R.color.system_neutral1_400);
        put(2_1_0500, android.R.color.system_neutral1_500);
        put(2_1_0600, android.R.color.system_neutral1_600);
        put(2_1_0700, android.R.color.system_neutral1_700);
        put(2_1_0800, android.R.color.system_neutral1_800);
        put(2_1_0900, android.R.color.system_neutral1_900);
        put(2_1_1000, android.R.color.system_neutral1_1000);
        put(2_2_0000, android.R.color.system_neutral2_0);
        put(2_2_0010, android.R.color.system_neutral2_10);
        put(2_2_0050, android.R.color.system_neutral2_50);
        put(2_2_0100, android.R.color.system_neutral2_100);
        put(2_2_0200, android.R.color.system_neutral2_200);
        put(2_2_0300, android.R.color.system_neutral2_300);
        put(2_2_0400, android.R.color.system_neutral2_400);
        put(2_2_0500, android.R.color.system_neutral2_500);
        put(2_2_0600, android.R.color.system_neutral2_600);
        put(2_2_0700, android.R.color.system_neutral2_700);
        put(2_2_0800, android.R.color.system_neutral2_800);
        put(2_2_0900, android.R.color.system_neutral2_900);
        put(2_2_1000, android.R.color.system_neutral2_1000);
    }};

    @SuppressLint("NewApi")
    public static int getSettingsIconBackgroundColor(int original) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Theme.getActiveTheme().isMonet()) {
            return Theme.getColor(Theme.key_windowBackgroundWhiteBlueHeader);
        } else {
            return original;
        }
    }

    @SuppressLint("NewApi")
    public static int getSettingsIconForegroundColor(int original) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Theme.getActiveTheme().isMonet()) {
            return Theme.getColor(Theme.key_windowBackgroundWhite);
        } else {
            return original;
        }
    }

    @SuppressLint("NewApi")
    public static boolean isMonet() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Theme.getActiveTheme().isMonet();
    }

    @SuppressLint("NewApi")
    public static int getSettingsIconContainerColor(int original) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Theme.getActiveTheme().isMonet()) {
            return getColor(Theme.isCurrentThemeDay() ? "a1_100" : "a1_700");
        } else {
            return original;
        }
    }

    @SuppressLint("NewApi")
    public static int getSettingsIconContainerForegroundColor(int original) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Theme.getActiveTheme().isMonet()) {
            return getColor(Theme.isCurrentThemeDay() ? "a1_900" : "a1_100");
        } else {
            return original;
        }
    }


    // used for screens that always render on a fixed palette regardless of the applied theme
    @SuppressLint("NewApi")
    public static int getAccentColor(int original) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Theme.getActiveTheme().isMonet()) {
            return Theme.getColor(Theme.key_featuredStickers_addButton);
        } else {
            return original;
        }
    }

    private static final String ACTION_OVERLAY_CHANGED = "android.intent.action.OVERLAY_CHANGED";
    private static final OverlayChangeReceiver overlayChangeReceiver = new OverlayChangeReceiver();

    public static int getColor(String color) {
        return getColor(color, false);
    }

    private static int adaptHue(int baseColor, int hueColor) {
        var hueoklch = OKLCH.rgb2oklch(OKLCH.rgb(hueColor));
        var oklch = OKLCH.rgb2oklch(OKLCH.rgb(baseColor));
        oklch[2] = hueoklch[2];
        if (Double.isNaN(hueoklch[2]) || hueoklch[1] < .08f) {
            oklch[1] = hueoklch[1];
        }
        return OKLCH.rgb(OKLCH.oklch2rgb(oklch));
    }

    public static int getColor(String rawColor, boolean amoled) {
        if (rawColor.length() < 4) {
            return 0;
        }
        var context = ApplicationLoader.applicationContext;
        if (rawColor.startsWith("monet")) {
            var primaryColor = context.getColor(android.R.color.system_accent1_400);
            if (rawColor.startsWith("monetRed")) {
                return adaptHue(primaryColor, Color.RED);
            } else {
                return adaptHue(primaryColor, Color.GREEN);
            }
        }
        String[] parts = rawColor.split("\\.");
        String colorToken = parts[0];
        var group = colorToken.charAt(0) == 'a' ? 1 : 2;
        var palette = Integer.parseInt(colorToken.substring(1, 2));
        var alphaStart = colorToken.indexOf("_", 3);
        int shade;
        int alpha;
        if (alphaStart > 0) {
            shade = Integer.parseInt(colorToken.substring(3, alphaStart));
            alpha = Integer.parseInt(colorToken.substring(alphaStart + 1));
        } else {
            shade = Integer.parseInt(colorToken.substring(3));
            alpha = -1;
        }
        if (amoled && group == 2 && palette == 1 && shade == 900) {
            shade = 1000;
        }
        var key = group * 1_0_0000 + palette * 1_0000 + shade;
        var id = IDS.get(key);
        if (id == 0) {
            return 0;
        }
        var color = context.getColor(id);
        if (alpha != -1) {
            color = ColorUtils.setAlphaComponent(color, alpha);
        }
        for (int i = 1; i < parts.length; i++) {
            String modifier = parts[i].trim().toLowerCase(Locale.US);
            if (modifier.length() < 2) {
                continue;
            }
            char type = modifier.charAt(0);
            int value;
            try {
                value = Integer.parseInt(modifier.substring(1));
            } catch (NumberFormatException ignore) {
                continue;
            }
            if (type == 'a') {
                color = ColorUtils.setAlphaComponent(color, Math.round(255f * value / 100f));
            } else if (type == 's') {
                color = ColorUtils.blendARGB(Color.WHITE, color, value / 100f);
            } else if (type == 'l') {
                color = ColorUtils.blendARGB(Color.BLACK, color, value / 100f);
            }
        }
        return color;
    }

    private static class OverlayChangeReceiver extends BroadcastReceiver {

        public void register(Context context) {
            IntentFilter packageFilter = new IntentFilter(ACTION_OVERLAY_CHANGED);
            packageFilter.addDataScheme("package");
            packageFilter.addDataSchemeSpecificPart("android", PatternMatcher.PATTERN_LITERAL);
            context.registerReceiver(this, packageFilter);
        }

        public void unregister(Context context) {
            context.unregisterReceiver(this);
        }

        @Override
        public void onReceive(Context context, Intent intent) {
            if (ACTION_OVERLAY_CHANGED.equals(intent.getAction())) {
                if (Theme.getActiveTheme().isMonet()) {
                    Theme.applyTheme(Theme.getActiveTheme(), Theme.isCurrentThemeNight());
                }
            }
        }
    }

    public static void registerReceiver(Context context) {
        overlayChangeReceiver.register(context);
    }

    public static void unregisterReceiver(Context context) {
        try {
            overlayChangeReceiver.unregister(context);
        } catch (IllegalArgumentException e) {
            FileLog.e(e);
        }
    }
}
