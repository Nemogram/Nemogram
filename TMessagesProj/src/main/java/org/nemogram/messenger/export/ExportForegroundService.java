package org.nemogram.messenger.export;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.nemogram.messenger.NemoConfig;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;

public class ExportForegroundService extends Service {

    private static final int NOTIFICATION_ID = 7;
    private static final String ACTION_CANCEL = "org.nemogram.messenger.export.CANCEL";

    public static void start(Context context) {
        try {
            Intent intent = new Intent(context, ExportForegroundService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, ExportForegroundService.class));
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    public static void updateProgress(Context context, int count) {
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, build(context, count).build());
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static NotificationCompat.Builder build(Context context, int count) {
        NotificationsController.checkOtherNotificationsChannel();
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent cancelIntent = PendingIntent.getService(
                context, 0,
                new Intent(context, ExportForegroundService.class).setAction(ACTION_CANCEL),
                flags);
        return new NotificationCompat.Builder(context, NotificationsController.OTHER_NOTIFICATIONS_CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setWhen(System.currentTimeMillis())
                .setContentTitle(LocaleController.getString(R.string.ExportChatNotificationTitle))
                .setContentText(LocaleController.formatString(R.string.ExportChatNotificationProgress, count))
                .setColor(NemoConfig.getNotificationColor())
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setProgress(0, 0, true)
                .addAction(R.drawable.msg_cancel, LocaleController.getString(R.string.Cancel), cancelIntent);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_CANCEL.equals(intent.getAction())) {
            ChatExportManager.getInstance().cancel();
            return START_NOT_STICKY;
        }
        try {
            Notification notification = build(this, 0).build();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onTimeout(int startId, int fgsType) {
        ChatExportManager.getInstance().cancel();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try {
            stopForeground(true);
        } catch (Throwable ignore) {
        }
        NotificationManagerCompat.from(ApplicationLoader.applicationContext).cancel(NOTIFICATION_ID);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
