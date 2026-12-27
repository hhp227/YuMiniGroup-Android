package com.hhp227.yu_minigroup.data.remote;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.messaging.FirebaseMessaging;
import com.hhp227.yu_minigroup.dto.NotificationItem;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// 알림 생성과 푸시 발송은 서버(Cloud Functions)가 하고, 앱은 읽기와 읽음 처리만 한다
public class NotificationRemoteDataSource {
    private final DatabaseReference mNotificationReference = FirebaseDatabase.getInstance().getReference("Notifications");

    private final DatabaseReference mTokenReference = FirebaseDatabase.getInstance().getReference("FcmTokens");

    private DatabaseReference mObservedReference;

    private ValueEventListener mValueEventListener;

    public void observeNotifications(String uid, Callback callback) {
        callback.onLoading();
        observe(mNotificationReference.child(uid), new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<Map.Entry<String, NotificationItem>> notificationItemList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    NotificationItem value = snapshot.getValue(NotificationItem.class);

                    if (value != null && value.getType() != null) {
                        notificationItemList.add(new AbstractMap.SimpleEntry<>(snapshot.getKey(), value));
                    }
                }
                Collections.sort(notificationItemList, (o1, o2) -> Long.compare(o2.getValue().getTimestamp(), o1.getValue().getTimestamp()));
                callback.onSuccess(notificationItemList);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    // 채팅방을 보고 있는 동안 그 방의 알림이 새로 와도 읽음으로 유지한다
    public void keepAsRead(String uid, String key) {
        observe(mNotificationReference.child(uid).child(key), new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (Boolean.FALSE.equals(dataSnapshot.child("read").getValue())) {
                    dataSnapshot.getRef().child("read").setValue(true);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
            }
        });
    }

    public void removeObserver() {
        if (mObservedReference != null && mValueEventListener != null) {
            mObservedReference.removeEventListener(mValueEventListener);
        }
        mObservedReference = null;
        mValueEventListener = null;
    }

    public void markAsRead(String uid, String key) {
        mNotificationReference.child(uid).child(key).child("read").setValue(true);
    }

    public void registerToken(String uid) {
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> registerToken(uid, token));
    }

    public void registerToken(String uid, String token) {
        mTokenReference.child(uid).child(token).setValue(ServerValue.TIMESTAMP);
    }

    // 로그아웃한 기기로 이전 사용자의 푸시가 가지 않도록 토큰을 지운다
    public void unregisterToken(String uid) {
        FirebaseMessaging firebaseMessaging = FirebaseMessaging.getInstance();

        firebaseMessaging.getToken().addOnSuccessListener(token -> {
            mTokenReference.child(uid).child(token).removeValue();
            firebaseMessaging.deleteToken();
        });
    }

    private void observe(DatabaseReference databaseReference, ValueEventListener valueEventListener) {
        removeObserver();
        mObservedReference = databaseReference;
        mValueEventListener = valueEventListener;
        databaseReference.addValueEventListener(valueEventListener);
    }
}
