package com.hhp227.yu_minigroup.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatRemoteDataSource {
    private final DatabaseReference mDatabaseReference = FirebaseDatabase.getInstance().getReference("Messages");

    private Query mNewMessageQuery;

    private ChildEventListener mNewMessageListener;

    public void fetchMessageList(String currentUserUid, String receiver, boolean isGroupChat, String cursor, int limit, Callback callback) {
        Query query = isGroupChat
                ? mDatabaseReference.child(receiver).orderByKey().limitToLast(limit)
                : mDatabaseReference.child(currentUserUid).child(receiver).orderByKey().limitToLast(limit);

        if (cursor != null) {
            query = query.endAt(cursor);
        }
        callback.onLoading();
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<Map.Entry<String, MessageItem>> messageItemList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    messageItemList.add(new AbstractMap.SimpleEntry<>(snapshot.getKey(), snapshot.getValue(MessageItem.class)));
                }
                callback.onSuccess(messageItemList);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    // afterKey부터 추가되는 메시지를 실시간 수신한다. startAt은 afterKey 자신도 포함하므로 중복은 호출부가 key로 거른다
    public void observeNewMessages(String currentUserUid, String receiver, boolean isGroupChat, String afterKey, Callback callback) {
        Query query = isGroupChat
                ? mDatabaseReference.child(receiver).orderByKey()
                : mDatabaseReference.child(currentUserUid).child(receiver).orderByKey();

        removeMessageObserver();
        mNewMessageQuery = afterKey != null ? query.startAt(afterKey) : query;
        mNewMessageListener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot snapshot, @Nullable String previousChildName) {
                callback.onSuccess(new AbstractMap.SimpleEntry<>(snapshot.getKey(), snapshot.getValue(MessageItem.class)));
            }

            @Override
            public void onChildChanged(@NonNull DataSnapshot snapshot, @Nullable String previousChildName) {
            }

            @Override
            public void onChildRemoved(@NonNull DataSnapshot snapshot) {
            }

            @Override
            public void onChildMoved(@NonNull DataSnapshot snapshot, @Nullable String previousChildName) {
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        };
        mNewMessageQuery.addChildEventListener(mNewMessageListener);
    }

    public void removeMessageObserver() {
        if (mNewMessageQuery != null && mNewMessageListener != null) {
            mNewMessageQuery.removeEventListener(mNewMessageListener);
        }
        mNewMessageQuery = null;
        mNewMessageListener = null;
    }

    // 보낸 메시지의 key를 반환한다. 실시간 수신으로 되돌아오는 같은 메시지를 거르는 데 쓴다
    @Nullable
    public String sendMessage(User user, String receiver, boolean isGroupChat, String text) {
        Map<String, Object> map = new HashMap<>();

        map.put("from", user.getUid());
        map.put("name", user.getName());
        map.put("message", text);
        map.put("type", "text");
        map.put("seen", false);
        map.put("timestamp", System.currentTimeMillis());
        if (isGroupChat) {
            DatabaseReference messageReference = mDatabaseReference.child(receiver).push();

            messageReference.setValue(map);
            return messageReference.getKey();
        } else {
            String receiverPath = receiver + "/" + user.getUid() + "/";
            String senderPath = user.getUid() + "/" + receiver + "/";
            String pushId = mDatabaseReference.child(user.getUid()).child(receiver).push().getKey();
            Map<String, Object> messageMap = new HashMap<>();

            if (pushId == null) {
                return null;
            }
            messageMap.put(receiverPath.concat(pushId), map);
            messageMap.put(senderPath.concat(pushId), map);
            mDatabaseReference.updateChildren(messageMap);
            return pushId;
        }
    }
}
