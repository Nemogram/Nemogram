package org.nemogram.messenger.pgp;

import android.app.Activity;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class PgpConfig {

    private static final String PREFS_NAME = "nemo_pgp";
    private static final Object sync = new Object();
    public static String providerPackage;
    private static SharedPreferences preferences;
    private static Gson gson;
    private static boolean loaded;
    private static Map<String, Long> dialogKeys = new HashMap<>();
    private static Set<String> encryptedDialogs = new HashSet<>();

    private static void ensureLoaded() {
        synchronized (sync) {
            if (loaded) {
                return;
            }
            preferences = ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Activity.MODE_PRIVATE);
            gson = new GsonBuilder().create();

            providerPackage = preferences.getString("providerPackage", null);

            dialogKeys = readStringLongMap(preferences.getString("dialogKeys", null));
            encryptedDialogs = readStringSet(preferences.getString("encryptedDialogs", null));
            migrateLegacyChatKeys();

            loaded = true;
        }
    }

    private static void migrateLegacyChatKeys() {
        boolean changed = false;
        if (preferences.contains("myKeyId")) {
            int account = UserConfig.selectedAccount;
            if (!preferences.contains("myKeyId" + account)) {
                preferences.edit()
                        .putLong("myKeyId" + account, preferences.getLong("myKeyId", 0))
                        .putString("myUserId" + account, preferences.getString("myUserId", null))
                        .apply();
                changed = true;
            }
            preferences.edit().remove("myKeyId").remove("myUserId").apply();
        }
        Map<String, Long> migratedKeys = new HashMap<>();
        for (Map.Entry<String, Long> entry : dialogKeys.entrySet()) {
            String key = entry.getKey();
            if (key.indexOf(':') < 0) {
                try {
                    key = dialogKey(UserConfig.selectedAccount, Long.parseLong(key));
                    changed = true;
                } catch (NumberFormatException ignored) {
                    continue;
                }
            }
            migratedKeys.put(key, entry.getValue());
        }
        Set<String> migratedDialogs = new HashSet<>();
        for (String key : encryptedDialogs) {
            if (key.indexOf(':') < 0) {
                try {
                    key = dialogKey(UserConfig.selectedAccount, Long.parseLong(key));
                    changed = true;
                } catch (NumberFormatException ignored) {
                    continue;
                }
            }
            migratedDialogs.add(key);
        }
        if (changed) {
            dialogKeys = migratedKeys;
            encryptedDialogs = migratedDialogs;
            preferences.edit()
                    .putString("dialogKeys", gson.toJson(dialogKeys))
                    .putString("encryptedDialogs", gson.toJson(encryptedDialogs))
                    .apply();
        }
    }

    private static String dialogKey(int account, long dialogId) {
        return account + ":" + dialogId;
    }

    private static Map<String, Long> readStringLongMap(String json) {
        if (json == null) {
            return new HashMap<>();
        }
        try {
            Type type = new TypeToken<HashMap<String, Long>>() {
            }.getType();
            Map<String, Long> map = gson.fromJson(json, type);
            return map != null ? map : new HashMap<>();
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private static Set<String> readStringSet(String json) {
        if (json == null) {
            return new HashSet<>();
        }
        try {
            Type type = new TypeToken<HashSet<String>>() {
            }.getType();
            Set<String> set = gson.fromJson(json, type);
            return set != null ? set : new HashSet<>();
        } catch (Exception e) {
            return new HashSet<>();
        }
    }

    public static boolean isProviderConfigured() {
        ensureLoaded();
        return providerPackage != null && !providerPackage.isEmpty();
    }

    public static String getProviderPackage() {
        ensureLoaded();
        return providerPackage;
    }

    public static void setProviderPackage(String packageName) {
        ensureLoaded();
        if (packageName != null && packageName.equals(providerPackage)) {
            return;
        }
        providerPackage = packageName;
        preferences.edit().putString("providerPackage", packageName).apply();
        // switching providers nukes the previously selected keys
        clearMyKeys();
        clearChatKeys();
        PgpServiceManager.getInstance().resetConnection();
    }

    public static long getMyKeyId(int account) {
        ensureLoaded();
        return preferences.getLong("myKeyId" + account, 0);
    }

    public static String getMyUserId(int account) {
        ensureLoaded();
        return preferences.getString("myUserId" + account, null);
    }

    public static void setMyKey(int account, long keyId, String userId) {
        ensureLoaded();
        preferences.edit()
                .putLong("myKeyId" + account, keyId)
                .putString("myUserId" + account, userId)
                .apply();
    }

    private static void clearMyKeys() {
        SharedPreferences.Editor editor = preferences.edit();
        for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
            editor.remove("myKeyId" + account);
            editor.remove("myUserId" + account);
        }
        editor.apply();
    }

    private static void clearChatKeys() {
        dialogKeys = new HashMap<>();
        encryptedDialogs = new HashSet<>();
        preferences.edit()
                .remove("dialogKeys")
                .remove("encryptedDialogs")
                .apply();
    }

    public static boolean isDialogEncrypted(int account, long dialogId) {
        ensureLoaded();
        return encryptedDialogs.contains(dialogKey(account, dialogId));
    }

    public static void setDialogEncrypted(int account, long dialogId, boolean encrypted) {
        ensureLoaded();
        String key = dialogKey(account, dialogId);
        if (encrypted) {
            encryptedDialogs.add(key);
        } else {
            encryptedDialogs.remove(key);
        }
        preferences.edit().putString("encryptedDialogs", gson.toJson(encryptedDialogs)).apply();
    }

    public static long getDialogKeyId(int account, long dialogId) {
        ensureLoaded();
        Long keyId = dialogKeys.get(dialogKey(account, dialogId));
        return keyId != null ? keyId : 0;
    }

    public static void setDialogKeyId(int account, long dialogId, long keyId) {
        ensureLoaded();
        String key = dialogKey(account, dialogId);
        if (keyId == 0) {
            dialogKeys.remove(key);
        } else {
            dialogKeys.put(key, keyId);
        }
        preferences.edit().putString("dialogKeys", gson.toJson(dialogKeys)).apply();
    }

    public static void resetAll() {
        ensureLoaded();
        providerPackage = null;
        dialogKeys = new HashMap<>();
        encryptedDialogs = new HashSet<>();
        preferences.edit().clear().apply();
        PgpServiceManager.getInstance().resetConnection();
    }
}
