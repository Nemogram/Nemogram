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
        if (rawColor == null) {
            return 0;
        }
        rawColor = rawColor.trim();
        if (rawColor.endsWith("h")) {
            rawColor = rawColor.substring(0, rawColor.length() - 1).trim();
        }
        if (rawColor.isEmpty()) {
            return 0;
        }
        try {
            final Context context = ApplicationLoader.applicationContext;
            if (rawColor.startsWith("monet")) {
                final int primaryColor = context.getColor(android.R.color.system_accent1_400);
                if (rawColor.startsWith("monetRed")) {
                    return adaptHue(primaryColor, Color.RED);
                }
                return adaptHue(primaryColor, Color.GREEN);
            }

            String params = null;
            final int parenStart = rawColor.indexOf('(');
            if (parenStart >= 0) {
                final int parenEnd = rawColor.indexOf(')', parenStart);
                params = rawColor.substring(parenStart + 1, parenEnd >= 0 ? parenEnd : rawColor.length());
                rawColor = rawColor.substring(0, parenStart).trim();
            }

            final String[] parts = rawColor.split("\\.");
            final String colorToken = parts[0].trim().toLowerCase(Locale.US);

            int color;
            int alpha = -1;
            switch (colorToken) {
                case "mblack":
                    color = 0xff000000;
                    break;
                case "mwhite":
                    color = 0xffffffff;
                    break;
                case "mred200":
                    color = 0xffef9a9a;
                    break;
                case "mred500":
                    color = 0xfff44336;
                    break;
                case "mred800":
                    color = 0xffc62828;
                    break;
                case "mgreen200":
                    color = 0xffa5d6a7;
                    break;
                case "mgreen500":
                    color = 0xff4caf50;
                    break;
                case "mgreen800":
                    color = 0xff2e7d32;
                    break;
                default: {
                    if (colorToken.length() < 4) {
                        return 0;
                    }
                    final char groupChar = colorToken.charAt(0);
                    if (groupChar != 'a' && groupChar != 'n') {
                        return 0;
                    }
                    final int group = groupChar == 'a' ? 1 : 2;
                    final int palette = Integer.parseInt(colorToken.substring(1, 2));
                    final int alphaStart = colorToken.indexOf('_', 3);
                    final int shade;
                    if (alphaStart > 0) {
                        shade = Integer.parseInt(colorToken.substring(3, alphaStart));
                        alpha = Integer.parseInt(colorToken.substring(alphaStart + 1));
                    } else {
                        shade = Integer.parseInt(colorToken.substring(3));
                    }
                    final int actualShade = amoled && group == 2 && palette == 1 && shade == 900 ? 1000 : shade;
                    final int key = group * 1_0_0000 + palette * 1_0000 + actualShade;
                    final int id = IDS.get(key);
                    if (id == 0) {
                        return 0;
                    }
                    color = context.getColor(id);
                    break;
                }
            }

            if (alpha != -1) {
                color = ColorUtils.setAlphaComponent(color, alpha);
            }
            for (int i = 1; i < parts.length; i++) {
                final String modifier = parts[i].trim().toLowerCase(Locale.US);
                if (modifier.length() < 2) {
                    continue;
                }
                color = applyModifier(color, modifier.charAt(0), modifier.substring(1));
            }
            if (params != null) {
                String alphaParam = null;
                for (String param : params.split(",")) {
                    final int eq = param.indexOf('=');
                    if (eq <= 0) {
                        continue;
                    }
                    final String type = param.substring(0, eq).trim().toLowerCase(Locale.US);
                    if (type.length() != 1) {
                        continue;
                    }
                    final String typeValue = param.substring(eq + 1).trim();
                    if (type.charAt(0) == 'a') {
                        alphaParam = typeValue;
                    } else {
                        color = applyModifier(color, type.charAt(0), typeValue);
                    }
                }
                if (alphaParam != null) {
                    color = applyModifier(color, 'a', alphaParam);
                }
            }
            return color;
        } catch (Exception e) {
            FileLog.e(e);
            return 0;
        }
    }

    private static int applyModifier(int color, char type, String rawValue) {
        final int value;
        try {
            value = Integer.parseInt(rawValue.trim());
        } catch (NumberFormatException e) {
            return color;
        }
        if (type == 'a') {
            return ColorUtils.setAlphaComponent(color, Math.round(255f * value / 100f));
        } else if (type == 's') {
            return ColorUtils.blendARGB(Color.WHITE, color, value / 100f);
        } else if (type == 'l') {
            return ColorUtils.blendARGB(Color.BLACK, color, value / 100f);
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
