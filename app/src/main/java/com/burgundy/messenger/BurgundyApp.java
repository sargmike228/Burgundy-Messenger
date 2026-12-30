package com.burgundy.messenger;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.burgundy.messenger.ui.MainActivity;
import com.burgundy.messenger.ui.theme.AppearancePreferences;

public final class BurgundyApp extends Application {
    public static final String EXTRA_OPEN_CHAT_ID = "com.burgundy.messenger.OPEN_CHAT_ID";
    private static final String MESSAGE_CHANNEL_ID = "burgundy_messages";

    @Override public void onCreate() {
        super.onCreate();
        AppearancePreferences.applySavedMode(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                NotificationChannel messages = new NotificationChannel(
                        "burgundy_messages",
                        "Сообщения Burgundy",
                        NotificationManager.IMPORTANCE_HIGH);
                messages.setDescription("Новые личные сообщения и публикации");
                manager.createNotificationChannel(messages);
                NotificationChannel calls = new NotificationChannel(
                        "burgundy_calls",
                        "Звонки Burgundy",
                        NotificationManager.IMPORTANCE_HIGH);
                calls.setDescription("Входящие вызовы");
                calls.setSound(null, null);
                manager.createNotificationChannel(calls);
            }
        }
    }

    public static void showMessageNotification(Context context, long chatId, String title,
                                               String message, boolean silent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        Intent intent = new Intent(context, MainActivity.class)
                .putExtra(EXTRA_OPEN_CHAT_ID, chatId)
                .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, (int) (chatId ^ (chatId >>> 32)),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, MESSAGE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_burgundy)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH);
        if (silent) notification.setSilent(true);
        try {
            NotificationManagerCompat.from(context).notify((int) (chatId ^ (chatId >>> 32)), notification.build());
        } catch (SecurityException error) {
            android.util.Log.w("Burgundy", "Notification permission is no longer granted", error);
        }
    }
}
