package com.hhp227.yu_minigroup.app;

import androidx.annotation.NonNull;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.dto.NotificationItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.NotificationHelper;

import java.util.Map;

public class NotificationMessagingService extends FirebaseMessagingService {
    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        User user = AppController.getInstance().getPreferenceManager().getUser();

        if (user != null && user.getUid() != null) {
            new NotificationRepository().registerToken(user.getUid(), token);
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        Map<String, String> data = remoteMessage.getData();
        User user = AppController.getInstance().getPreferenceManager().getUser();

        // 로그아웃했거나 다른 계정으로 바뀐 기기에는 표시하지 않는다
        if (user == null || user.getUid() == null || !user.getUid().equals(data.get("uid"))) {
            return;
        }
        if (NotificationItem.TYPE_CHAT.equals(data.get("type")) && NotificationHelper.isChatRoomOpen(data.get("targetId"))) {
            return;
        }
        NotificationHelper.show(this, data);
    }
}
