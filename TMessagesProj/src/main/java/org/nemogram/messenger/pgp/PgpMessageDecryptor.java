package org.nemogram.messenger.pgp;

import android.app.PendingIntent;

import org.openintents.openpgp.OpenPgpSignatureResult;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;

public class PgpMessageDecryptor {

    public static void decryptAsync(MessageObject messageObject) {
        messageObject.pgpDecryptState = MessageObject.PGP_DECRYPT_STATE_DECRYPTING;
        if (!PgpConfig.isProviderConfigured() || messageObject.pgpArmoredText == null) {
            markFailed(messageObject);
            return;
        }
        PgpServiceManager.getInstance().decrypt(messageObject.pgpArmoredText, new PgpServiceManager.PgpResultCallback<PgpServiceManager.PgpDecryptResult>() {
            @Override
            public void onSuccess(PgpServiceManager.PgpDecryptResult result) {
                AndroidUtilities.runOnUIThread(() -> {
                    String plainText = AndroidUtilities.getSafeString(result.text);
                    String warning = signatureWarning(result.signatureStatus);
                    if (warning != null) {
                        plainText = plainText + "\n\n" + warning;
                    }
                    messageObject.pgpDecryptState = MessageObject.PGP_DECRYPT_STATE_DONE;
                    messageObject.pgpDecryptedText = plainText;
                    messageObject.messageText = plainText;
                    // without this the bubble would keep old size
                    messageObject.forceUpdate = true;
                    messageObject.generateLayout(null);
                    NotificationCenter.getInstance(messageObject.currentAccount)
                            .postNotificationName(NotificationCenter.messagePgpDecrypted, messageObject);
                });
            }

            @Override
            public void userInteractionRequired(PendingIntent pendingIntent) {
                markFailed(messageObject);
            }

            @Override
            public void onError(String message) {
                markFailed(messageObject);
            }
        });
    }

    private static String signatureWarning(int signatureStatus) {
        switch (signatureStatus) {
            case OpenPgpSignatureResult.RESULT_VALID_CONFIRMED:
                return null;
            case OpenPgpSignatureResult.RESULT_NO_SIGNATURE:
                return LocaleController.getString(R.string.PgpMessageNotSigned);
            case OpenPgpSignatureResult.RESULT_KEY_MISSING:
                return LocaleController.getString(R.string.PgpSignatureKeyMissing);
            case OpenPgpSignatureResult.RESULT_VALID_UNCONFIRMED:
            default:
                return LocaleController.getString(R.string.PgpSignatureUnconfirmed);
        }
    }

    private static void markFailed(MessageObject messageObject) {
        AndroidUtilities.runOnUIThread(() -> {
            messageObject.pgpDecryptState = MessageObject.PGP_DECRYPT_STATE_FAILED;
            messageObject.messageText = LocaleController.getString(R.string.PgpDecryptFailed);
            messageObject.forceUpdate = true;
            messageObject.generateLayout(null);
            NotificationCenter.getInstance(messageObject.currentAccount)
                    .postNotificationName(NotificationCenter.messagePgpDecrypted, messageObject);
        });
    }
}
