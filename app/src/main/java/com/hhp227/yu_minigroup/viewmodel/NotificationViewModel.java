package com.hhp227.yu_minigroup.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.dto.NotificationItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.List;
import java.util.Map;

public class NotificationViewModel extends ListViewModel<Map.Entry<String, NotificationItem>> {
    private final NotificationRepository mNotificationRepository;

    private final User mUser = AppController.getInstance().getPreferenceManager().getUser();

    private final LiveData<Boolean> mHasUnread = Transformations.map(getItemList(), notificationItemList -> {
        for (Map.Entry<String, NotificationItem> entry : notificationItemList) {
            if (!entry.getValue().isRead()) {
                return true;
            }
        }
        return false;
    });

    public NotificationViewModel(NotificationRepository notificationRepository) {
        mNotificationRepository = notificationRepository;

        if (mUser != null) {
            observeNotifications();
        }
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        mNotificationRepository.removeObserver();
    }

    public User getUser() {
        return mUser;
    }

    public LiveData<Boolean> hasUnread() {
        return mHasUnread;
    }

    public void markAsRead(String key) {
        if (mUser != null) {
            mNotificationRepository.markAsRead(mUser.getUid(), key);
        }
    }

    private void observeNotifications() {
        mNotificationRepository.observeNotifications(mUser.getUid(), new Callback() {
            @SuppressWarnings("unchecked")
            @Override
            public <T> void onSuccess(T data) {
                setLoading(false);
                setItemList((List<Map.Entry<String, NotificationItem>>) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage("알림을 불러오지 못했습니다.");
            }

            @Override
            public void onLoading() {
                setLoading(true);
            }
        });
    }
}
