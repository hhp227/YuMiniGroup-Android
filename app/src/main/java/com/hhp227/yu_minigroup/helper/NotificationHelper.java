package com.hhp227.yu_minigroup.helper;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.activity.NotificationActivity;

import java.util.Map;

public class NotificationHelper {
    private static final String CHANNEL_ID = "notification";

    private static final int NOTIFICATION_ID = 0;

    // 지금 화면에 보이는 채팅방(그룹 key 또는 상대 uid)
    private static String sOpenChatRoom;

    public static String getChatKey(String receiver) {
        return "chat_" + receiver;
    }

    public static void enterChatRoom(Context context, String receiver) {
        sOpenChatRoom = receiver;
        cancel(context, getChatKey(receiver));
    }

    public static void leaveChatRoom(String receiver) {
        if (receiver != null && receiver.equals(sOpenChatRoom)) {
            sOpenChatRoom = null;
        }
    }

    public static boolean isChatRoomOpen(String receiver) {
        return receiver != null && receiver.equals(sOpenChatRoom);
    }

    // data는 서버가 보낸 푸시 내용. 같은 key의 알림(같은 채팅방)은 새 내용으로 바뀐다
    public static void show(Context context, Map<String, String> data) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        String key = data.get("key");
        Intent intent = new Intent(context, NotificationActivity.class);

        for (Map.Entry<String, String> entry : data.entrySet()) {
            intent.putExtra(entry.getKey(), entry.getValue());
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, String.valueOf(key).hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        createChannel(context);
        NotificationManagerCompat.from(context).notify(key, NOTIFICATION_ID, new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications_white_24dp)
                .setColor(ContextCompat.getColor(context, R.color.colorPrimary))
                .setContentTitle(data.get("title"))
                .setContentText(data.get("body"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build());
    }

    public static void cancel(Context context, String key) {
        NotificationManagerCompat.from(context).cancel(key, NOTIFICATION_ID);
    }

    public static void cancelAll(Context context) {
        NotificationManagerCompat.from(context).cancelAll();
    }

    private static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(CHANNEL_ID, context.getString(R.string.title_notification), NotificationManager.IMPORTANCE_HIGH));
        }
    }
}
