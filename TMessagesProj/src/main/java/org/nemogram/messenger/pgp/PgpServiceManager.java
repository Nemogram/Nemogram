package org.nemogram.messenger.pgp;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import org.openintents.openpgp.IOpenPgpService2;
import org.openintents.openpgp.OpenPgpDecryptionResult;
import org.openintents.openpgp.OpenPgpError;
import org.openintents.openpgp.OpenPgpSignatureResult;
import org.openintents.openpgp.util.OpenPgpApi;
import org.openintents.openpgp.util.OpenPgpServiceConnection;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class PgpServiceManager {

    public static final int REQUEST_CODE_USER_INTERACTION = 71583;
    private static volatile PgpServiceManager instance;
    private final List<Runnable> onBoundQueue = new ArrayList<>();
    private volatile OpenPgpServiceConnection serviceConnection;
    private String boundPackage;
    private PendingResume pendingResume;
    private OpenPgpApi openPgpApi;
    private boolean everBound;
    private volatile boolean serviceUnavailable;

    public static PgpServiceManager getInstance() {
        if (instance == null) {
            synchronized (PgpServiceManager.class) {
                if (instance == null) {
                    instance = new PgpServiceManager();
                }
            }
        }
        return instance;
    }

    private static byte[] toBytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    public static void startUserInteraction(Activity activity, PendingIntent pendingIntent) {
        if (activity == null || pendingIntent == null) {
            FileLog.e("PGP: missing user interaction intent");
            PgpServiceManager manager = getInstance();
            PendingResume resume = manager.pendingResume;
            manager.pendingResume = null;
            if (resume != null) {
                resume.onResumed(Activity.RESULT_CANCELED, null);
            }
            return;
        }
        try {
            activity.startIntentSenderForResult(pendingIntent.getIntentSender(), REQUEST_CODE_USER_INTERACTION, null, 0, 0, 0);
        } catch (IntentSender.SendIntentException e) {
            FileLog.e(e);
        }
    }

    public List<String> findAvailableProviders() {
        List<String> result = new ArrayList<>();
        try {
            PackageManager pm = ApplicationLoader.applicationContext.getPackageManager();
            Intent intent = new Intent(OpenPgpApi.SERVICE_INTENT_2);
            List<ResolveInfo> resolveInfos = pm.queryIntentServices(intent, 0);
            if (resolveInfos != null) {
                for (ResolveInfo info : resolveInfos) {
                    if (info.serviceInfo != null) {
                        result.add(info.serviceInfo.packageName);
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        return result;
    }

    public boolean isProviderInstalled(String packageName) {
        try {
            ApplicationLoader.applicationContext.getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void bindIfNeeded(Runnable onBound) {
        String provider = PgpConfig.getProviderPackage();
        if (provider == null) {
            onBound.run();
            return;
        }
        synchronized (this) {
            if (serviceConnection != null && provider.equals(boundPackage)) {
                if (serviceConnection.isBound()) {
                    // run outside the lock
                } else if (!everBound) {
                    // the provider is still binding
                    onBoundQueue.add(onBound);
                    return;
                } else {
                    // the provider was connected and died, reconnect
                    unbindSafely();
                    serviceConnection = null;
                    openPgpApi = null;
                    everBound = false;
                }
            } else if (serviceConnection != null) {
                unbindSafely();
                serviceConnection = null;
                openPgpApi = null;
                everBound = false;
            }
            if (serviceConnection == null) {
                boundPackage = provider;
                onBoundQueue.add(onBound);
                serviceUnavailable = false;
                final String bindingPackage = provider;
                serviceConnection = new OpenPgpServiceConnection(ApplicationLoader.applicationContext, provider, new OpenPgpServiceConnection.OnBound() {
                    @Override
                    public void onBound(IOpenPgpService2 service) {
                        List<Runnable> queue;
                        synchronized (PgpServiceManager.this) {
                            if (!bindingPackage.equals(boundPackage)) {
                                return;
                            }
                            everBound = true;
                            serviceUnavailable = false;
                            queue = new ArrayList<>(onBoundQueue);
                            onBoundQueue.clear();
                        }
                        for (Runnable r : queue) {
                            r.run();
                        }
                    }

                    @Override
                    public void onError(Exception e) {
                        handleBindError(bindingPackage, e);
                    }
                });
                serviceConnection.bindToService();
                return;
            }
        }
        onBound.run();
    }

    private void handleBindError(String provider, Exception e) {
        FileLog.e("PGP: failed to bind to " + provider, e);
        List<Runnable> queue;
        synchronized (this) {
            if (!provider.equals(boundPackage)) {
                return;
            }
            queue = new ArrayList<>(onBoundQueue);
            onBoundQueue.clear();
            unbindSafely();
            serviceConnection = null;
            boundPackage = null;
            openPgpApi = null;
            everBound = false;
            serviceUnavailable = true;
        }
        for (Runnable r : queue) {
            r.run();
        }
        synchronized (this) {
            serviceUnavailable = false;
        }
    }

    private void unbindSafely() {
        OpenPgpServiceConnection connection = serviceConnection;
        if (connection == null) {
            return;
        }
        try {
            connection.unbindFromService();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private boolean isServiceReady() {
        OpenPgpServiceConnection connection = serviceConnection;
        return !serviceUnavailable && PgpConfig.isProviderConfigured() && connection != null && connection.getService() != null;
    }

    private synchronized OpenPgpApi api() {
        if (openPgpApi == null) {
            OpenPgpServiceConnection connection = serviceConnection;
            if (connection == null || connection.getService() == null) {
                return null;
            }
            openPgpApi = new OpenPgpApi(ApplicationLoader.applicationContext, connection.getService());
        }
        return openPgpApi;
    }

    public void encrypt(int account, long[] recipientKeyIds, String plainText, PgpResultCallback<String> callback) {
        bindIfNeeded(() -> {
            if (!isServiceReady()) {
                callback.onError("OpenPGP provider is not available");
                return;
            }
            List<Long> keyIds = new ArrayList<>();
            for (long id : recipientKeyIds) {
                if (id != 0) {
                    keyIds.add(id);
                }
            }
            long myKeyId = PgpConfig.getMyKeyId(account);
            if (myKeyId != 0 && !keyIds.contains(myKeyId)) {
                keyIds.add(myKeyId);
            }
            if (keyIds.isEmpty()) {
                callback.onError("No recipient key selected for this chat");
                return;
            }
            long[] ids = new long[keyIds.size()];
            for (int i = 0; i < ids.length; i++) {
                ids[i] = keyIds.get(i);
            }

            Intent data = new Intent();
            data.setAction(myKeyId != 0 ? OpenPgpApi.ACTION_SIGN_AND_ENCRYPT : OpenPgpApi.ACTION_ENCRYPT);
            data.putExtra(OpenPgpApi.EXTRA_KEY_IDS, ids);
            if (myKeyId != 0) {
                data.putExtra(OpenPgpApi.EXTRA_SIGN_KEY_ID, myKeyId);
            }
            data.putExtra(OpenPgpApi.EXTRA_REQUEST_ASCII_ARMOR, true);

            requestText(data, toBytes(plainText), callback);
        });
    }

    public void decrypt(String armoredCipherText, PgpResultCallback<PgpDecryptResult> callback) {
        bindIfNeeded(() -> {
            if (!isServiceReady()) {
                callback.onError("OpenPGP provider is not available");
                return;
            }
            Intent data = new Intent();
            data.setAction(OpenPgpApi.ACTION_DECRYPT_VERIFY);
            requestDecrypt(data, toBytes(armoredCipherText), callback);
        });
    }

    private void requestDecrypt(Intent data, byte[] inputBytes, PgpResultCallback<PgpDecryptResult> callback) {
        ByteArrayInputStream is = new ByteArrayInputStream(inputBytes);
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        OpenPgpApi.IOpenPgpCallback apiCallback = result -> handleDecryptResult(result, os, inputBytes, callback);
        OpenPgpApi api = api();
        if (api == null) {
            callback.onError("OpenPGP provider is not available");
            return;
        }
        api.executeApiAsync(data, is, os, apiCallback);
    }

    private static String decodeText(byte[] bytes, String charsetName) {
        Charset charset = StandardCharsets.UTF_8;
        if (charsetName != null) {
            try {
                charset = Charset.forName(charsetName);
            } catch (Exception ignored) {
            }
        }
        return new String(bytes, charset);
    }

    private void handleDecryptResult(Intent result, ByteArrayOutputStream os, byte[] originalInputBytes, PgpResultCallback<PgpDecryptResult> callback) {
        int resultCode = result.getIntExtra(OpenPgpApi.RESULT_CODE, OpenPgpApi.RESULT_CODE_ERROR);
        switch (resultCode) {
            case OpenPgpApi.RESULT_CODE_SUCCESS: {
                OpenPgpDecryptionResult decryption = result.getParcelableExtra(OpenPgpApi.RESULT_DECRYPTION);
                int decryptionStatus = decryption != null ? decryption.getResult() : OpenPgpDecryptionResult.RESULT_ENCRYPTED;
                if (decryptionStatus != OpenPgpDecryptionResult.RESULT_ENCRYPTED) {
                    callback.onError("Message is not encrypted");
                    return;
                }
                OpenPgpSignatureResult signature = result.getParcelableExtra(OpenPgpApi.RESULT_SIGNATURE);
                int signatureStatus = signature != null ? signature.getResult() : OpenPgpSignatureResult.RESULT_NO_SIGNATURE;
                switch (signatureStatus) {
                    case OpenPgpSignatureResult.RESULT_INVALID_SIGNATURE:
                    case OpenPgpSignatureResult.RESULT_INVALID_KEY_REVOKED:
                    case OpenPgpSignatureResult.RESULT_INVALID_KEY_EXPIRED:
                    case OpenPgpSignatureResult.RESULT_INVALID_INSECURE:
                        callback.onError("Invalid OpenPGP signature");
                        return;
                }
                String text = decodeText(os.toByteArray(), result.getStringExtra(OpenPgpApi.RESULT_CHARSET));
                callback.onSuccess(new PgpDecryptResult(
                        text,
                        decryptionStatus,
                        signatureStatus,
                        signature != null ? signature.getPrimaryUserId() : null,
                        signature != null ? signature.getKeyId() : 0
                ));
                break;
            }
            case OpenPgpApi.RESULT_CODE_USER_INTERACTION_REQUIRED: {
                PendingIntent pi = result.getParcelableExtra(OpenPgpApi.RESULT_INTENT);
                pendingResume = (resultCode2, resumedData) -> {
                    if (resultCode2 != Activity.RESULT_OK || resumedData == null) {
                        callback.onError("Cancelled");
                        return;
                    }
                    requestDecrypt(resumedData, originalInputBytes, callback);
                };
                callback.userInteractionRequired(pi);
                break;
            }
            case OpenPgpApi.RESULT_CODE_ERROR:
            default: {
                OpenPgpError error = result.getParcelableExtra(OpenPgpApi.RESULT_ERROR);
                callback.onError(error != null ? error.getMessage() : "Unknown OpenPGP provider error");
                break;
            }
        }
    }

    private void requestText(Intent data, byte[] inputBytes, PgpResultCallback<String> callback) {
        ByteArrayInputStream is = new ByteArrayInputStream(inputBytes);
        ByteArrayOutputStream os = new ByteArrayOutputStream();
        OpenPgpApi.IOpenPgpCallback apiCallback = result -> handleTextResult(result, os, inputBytes, callback);
        OpenPgpApi api = api();
        if (api == null) {
            callback.onError("OpenPGP provider is not available");
            return;
        }
        api.executeApiAsync(data, is, os, apiCallback);
    }

    private void handleTextResult(Intent result, ByteArrayOutputStream os, byte[] originalInputBytes, PgpResultCallback<String> callback) {
        int resultCode = result.getIntExtra(OpenPgpApi.RESULT_CODE, OpenPgpApi.RESULT_CODE_ERROR);
        switch (resultCode) {
            case OpenPgpApi.RESULT_CODE_SUCCESS: {
                String text = new String(os.toByteArray(), StandardCharsets.UTF_8);
                if (!PgpUtils.isArmoredMessage(text)) {
                    callback.onError("OpenPGP provider returned an invalid message");
                    return;
                }
                callback.onSuccess(text);
                break;
            }
            case OpenPgpApi.RESULT_CODE_USER_INTERACTION_REQUIRED: {
                PendingIntent pi = result.getParcelableExtra(OpenPgpApi.RESULT_INTENT);
                pendingResume = (resultCode2, resumedData) -> {
                    if (resultCode2 != Activity.RESULT_OK || resumedData == null) {
                        callback.onError("Cancelled");
                        return;
                    }
                    requestText(resumedData, originalInputBytes, callback);
                };
                callback.userInteractionRequired(pi);
                break;
            }
            case OpenPgpApi.RESULT_CODE_ERROR:
            default: {
                OpenPgpError error = result.getParcelableExtra(OpenPgpApi.RESULT_ERROR);
                callback.onError(error != null ? error.getMessage() : "Unknown OpenPGP provider error");
                break;
            }
        }
    }

    public boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_CODE_USER_INTERACTION || pendingResume == null) {
            return false;
        }
        PendingResume resume = pendingResume;
        pendingResume = null;
        resume.onResumed(resultCode, data);
        return true;
    }

    public void pickMyKey(int account, PgpResultCallback<Long> callback) {
        bindIfNeeded(() -> {
            if (!isServiceReady()) {
                callback.onError("OpenPGP provider is not available");
                return;
            }
            Intent data = new Intent();
            data.setAction(OpenPgpApi.ACTION_GET_SIGN_KEY_ID);
            requestGetSignKeyId(account, data, callback);
        });
    }

    private void requestGetSignKeyId(int account, Intent data, PgpResultCallback<Long> callback) {
        OpenPgpApi.IOpenPgpCallback apiCallback = result -> handleGetSignKeyIdResult(account, result, callback);
        OpenPgpApi api = api();
        if (api == null) {
            callback.onError("OpenPGP provider is not available");
            return;
        }
        api.executeApiAsync(data, null, null, apiCallback);
    }

    private void handleGetSignKeyIdResult(int account, Intent result, PgpResultCallback<Long> callback) {
        int resultCode = result.getIntExtra(OpenPgpApi.RESULT_CODE, OpenPgpApi.RESULT_CODE_ERROR);
        if (resultCode == OpenPgpApi.RESULT_CODE_SUCCESS) {
            long keyId = result.getLongExtra(OpenPgpApi.EXTRA_SIGN_KEY_ID, 0);
            callback.onSuccess(keyId);
            if (keyId != 0) {
                PgpConfig.setMyKey(account, keyId, null);
            }
        } else if (resultCode == OpenPgpApi.RESULT_CODE_USER_INTERACTION_REQUIRED) {
            PendingIntent pi = result.getParcelableExtra(OpenPgpApi.RESULT_INTENT);
            pendingResume = (resultCode2, resumedData) -> {
                if (resultCode2 != Activity.RESULT_OK || resumedData == null) {
                    callback.onError("Cancelled");
                    return;
                }
                requestGetSignKeyId(account, resumedData, callback);
            };
            callback.userInteractionRequired(pi);
        } else {
            OpenPgpError error = result.getParcelableExtra(OpenPgpApi.RESULT_ERROR);
            callback.onError(error != null ? error.getMessage() : "Unknown OpenPGP provider error");
        }
    }

    public void ensureKeyAvailable(long keyId, PgpResultCallback<Boolean> callback) {
        bindIfNeeded(() -> {
            if (!isServiceReady()) {
                callback.onError("OpenPGP provider is not available");
                return;
            }
            Intent data = new Intent();
            data.setAction(OpenPgpApi.ACTION_GET_KEY);
            data.putExtra(OpenPgpApi.EXTRA_KEY_ID, keyId);
            requestGetKey(data, callback);
        });
    }

    private void requestGetKey(Intent data, PgpResultCallback<Boolean> callback) {
        OpenPgpApi.IOpenPgpCallback apiCallback = result -> handleGetKeyResult(result, callback);
        OpenPgpApi api = api();
        if (api == null) {
            callback.onError("OpenPGP provider is not available");
            return;
        }
        api.executeApiAsync(data, null, null, apiCallback);
    }

    private void handleGetKeyResult(Intent result, PgpResultCallback<Boolean> callback) {
        int resultCode = result.getIntExtra(OpenPgpApi.RESULT_CODE, OpenPgpApi.RESULT_CODE_ERROR);
        if (resultCode == OpenPgpApi.RESULT_CODE_SUCCESS) {
            callback.onSuccess(true);
        } else if (resultCode == OpenPgpApi.RESULT_CODE_USER_INTERACTION_REQUIRED) {
            PendingIntent pi = result.getParcelableExtra(OpenPgpApi.RESULT_INTENT);
            pendingResume = (resultCode2, resumedData) -> {
                if (resultCode2 != Activity.RESULT_OK || resumedData == null) {
                    callback.onError("Cancelled");
                    return;
                }
                requestGetKey(resumedData, callback);
            };
            callback.userInteractionRequired(pi);
        } else {
            OpenPgpError error = result.getParcelableExtra(OpenPgpApi.RESULT_ERROR);
            callback.onError(error != null ? error.getMessage() : "Key not found");
        }
    }

    public void resetConnection() {
        List<Runnable> queue;
        PendingResume resume;
        synchronized (this) {
            resume = pendingResume;
            pendingResume = null;
            queue = new ArrayList<>(onBoundQueue);
            onBoundQueue.clear();
            serviceUnavailable = true;
        }
        if (resume != null) {
            resume.onResumed(Activity.RESULT_CANCELED, null);
        }
        for (Runnable r : queue) {
            r.run();
        }
        unbindSafely();
        synchronized (this) {
            serviceConnection = null;
            boundPackage = null;
            openPgpApi = null;
            everBound = false;
            serviceUnavailable = false;
        }
    }

    public interface PgpResultCallback<T> {
        void onSuccess(T result);

        void userInteractionRequired(PendingIntent pendingIntent);

        void onError(String message);
    }

    public static class PgpDecryptResult {
        public final String text;
        public final int decryptionStatus;
        public final int signatureStatus;
        public final String signerUserId;
        public final long signerKeyId;

        public PgpDecryptResult(String text, int decryptionStatus, int signatureStatus, String signerUserId, long signerKeyId) {
            this.text = text;
            this.decryptionStatus = decryptionStatus;
            this.signatureStatus = signatureStatus;
            this.signerUserId = signerUserId;
            this.signerKeyId = signerKeyId;
        }
    }

    private interface PendingResume {
        void onResumed(int resultCode, Intent data);
    }
}
