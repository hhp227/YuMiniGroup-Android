package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.remote.NotificationRemoteDataSource;
import com.hhp227.yu_minigroup.helper.Callback;

public class NotificationRepository {
    private final NotificationRemoteDataSource mNotificationRemoteDataSource = new NotificationRemoteDataSource();

    public void observeNotifications(String uid, Callback callback) {
        mNotificationRemoteDataSource.observeNotifications(uid, callback);
    }

    public void keepAsRead(String uid, String key) {
        mNotificationRemoteDataSource.keepAsRead(uid, key);
    }

    public void removeObserver() {
        mNotificationRemoteDataSource.removeObserver();
    }

    public void markAsRead(String uid, String key) {
        mNotificationRemoteDataSource.markAsRead(uid, key);
    }

    public void registerToken(String uid) {
        mNotificationRemoteDataSource.registerToken(uid);
    }

    public void registerToken(String uid, String token) {
        mNotificationRemoteDataSource.registerToken(uid, token);
    }

    public void unregisterToken(String uid) {
        mNotificationRemoteDataSource.unregisterToken(uid);
    }
}
