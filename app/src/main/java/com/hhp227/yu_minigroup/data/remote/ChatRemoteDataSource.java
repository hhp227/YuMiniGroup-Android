package com.hhp227.yu_minigroup.data.remote;

import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.hhp227.yu_minigroup.dto.ChatRoomItem;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class ChatRemoteDataSource {
    private final DatabaseReference mDatabaseReference = FirebaseDatabase.getInstance().getReference("Messages");

    private Query mNewMessageQuery;

    private ChildEventListener mNewMessageListener;

    /**
     * 가입한 그룹의 채팅방과 대화한 적이 있는 1:1 채팅방을 최근 메시지 순으로 모은다. 메시지가 없는 그룹은 뒤에 이름순으로 두고,
     * 한쪽만 실패하면 읽은 쪽이라도 보여준다.
     */
    public void fetchChatRoomList(String currentUserUid, Callback callback) {
        List<ChatRoomItem> chatRoomItemList = new ArrayList<>();
        List<Throwable> throwableList = new ArrayList<>();
        AtomicInteger remaining = new AtomicInteger(2);
        Callback chatRoomCallback = new Callback() {
            @SuppressWarnings("unchecked")
            @Override
            public <T> void onSuccess(T data) {
                chatRoomItemList.addAll((List<ChatRoomItem>) data);
                complete();
            }

            @Override
            public void onFailure(Throwable throwable) {
                throwableList.add(throwable);
                complete();
            }

            @Override
            public void onLoading() {
            }

            private void complete() {
                if (remaining.decrementAndGet() == 0) {
                    if (chatRoomItemList.isEmpty() && !throwableList.isEmpty()) {
                        callback.onFailure(throwableList.get(0));
                    } else {
                        Collections.sort(chatRoomItemList, (o1, o2) -> o1.getTimestamp() != o2.getTimestamp() ? Long.compare(o2.getTimestamp(), o1.getTimestamp()) : o1.getName().compareTo(o2.getName()));
                        callback.onSuccess(chatRoomItemList);
                    }
                }
            }
        };

        callback.onLoading();
        fetchGroupChatRoomList(currentUserUid, chatRoomCallback);
        fetchDirectChatRoomList(currentUserUid, chatRoomCallback);
    }

    private void fetchGroupChatRoomList(String currentUserUid, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("UserGroupList");

        databaseReference.child(currentUserUid).orderByValue().equalTo(true).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<ChatRoomItem> chatRoomItemList = new ArrayList<>();
                AtomicInteger remaining = new AtomicInteger((int) dataSnapshot.getChildrenCount());
                AtomicInteger failed = new AtomicInteger();

                if (dataSnapshot.hasChildren()) {
                    for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                        fetchGroupChatRoom(snapshot.getKey(), new Callback() {
                            @Override
                            public <T> void onSuccess(T data) {
                                if (data != null) {
                                    chatRoomItemList.add((ChatRoomItem) data);
                                }
                                complete(null);
                            }

                            @Override
                            public void onFailure(Throwable throwable) {
                                failed.incrementAndGet();
                                complete(throwable);
                            }

                            @Override
                            public void onLoading() {
                            }

                            private void complete(Throwable throwable) {
                                if (remaining.decrementAndGet() == 0) {
                                    if (failed.get() == dataSnapshot.getChildrenCount() && throwable != null) {
                                        callback.onFailure(throwable);
                                    } else {
                                        callback.onSuccess(chatRoomItemList);
                                    }
                                }
                            }
                        });
                    }
                } else {
                    callback.onSuccess(chatRoomItemList);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    // 아직 메시지가 없는 그룹은 메시지 없이(timestamp 0) 넘기고, 이미 폐쇄된 그룹이면 null을 넘긴다
    private void fetchGroupChatRoom(String groupKey, Callback callback) {
        mDatabaseReference.child(groupKey).orderByKey().limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot messageSnapshot) {
                DataSnapshot lastMessage = messageSnapshot.hasChildren() ? messageSnapshot.getChildren().iterator().next() : null;
                String message = lastMessage != null ? getString(lastMessage, "message") : null;
                long timestamp = lastMessage != null ? getTimestamp(lastMessage) : 0;

                FirebaseDatabase.getInstance().getReference("Groups").child(groupKey).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot groupSnapshot) {
                        String name = getString(groupSnapshot, "name");

                        callback.onSuccess(name != null ? new ChatRoomItem(groupKey, true, name, getString(groupSnapshot, "image"), message, timestamp) : null);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        callback.onFailure(databaseError.toException());
                    }
                });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    // 상대방 이름은 상대방이 보낸 가장 최근 메시지에서 찾고, 내가 보낸 메시지만 있으면 Users에서 읽는다
    private void fetchDirectChatRoomList(String currentUserUid, Callback callback) {
        mDatabaseReference.child(currentUserUid).addListenerForSingleValueEvent(new ValueEventListener() {
            private final List<ChatRoomItem> chatRoomItemList = new ArrayList<>();

            private final AtomicInteger remaining = new AtomicInteger();

            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                remaining.set((int) dataSnapshot.getChildrenCount());
                if (dataSnapshot.hasChildren()) {
                    for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                        String uid = snapshot.getKey();
                        DataSnapshot lastMessage = null;
                        String name = null;

                        for (DataSnapshot messageSnapshot : snapshot.getChildren()) {
                            lastMessage = messageSnapshot;
                            if (!currentUserUid.equals(getString(messageSnapshot, "from")) && !TextUtils.isEmpty(getString(messageSnapshot, "name"))) {
                                name = getString(messageSnapshot, "name");
                            }
                        }
                        final DataSnapshot message = lastMessage;

                        // 자식이 있는 노드만 읽히므로 메시지는 항상 하나 이상 있다
                        if (name != null) {
                            complete(createItem(uid, name, message));
                        } else {
                            FirebaseDatabase.getInstance().getReference("Users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot userSnapshot) {
                                    complete(createItem(uid, UserRemoteDataSource.resolveName(userSnapshot, uid), message));
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError databaseError) {
                                    complete(createItem(uid, uid, message)); // 이름을 못 읽어도 채팅방 자체는 보여준다
                                }
                            });
                        }
                    }
                } else {
                    callback.onSuccess(chatRoomItemList);
                }
            }

            private void complete(ChatRoomItem chatRoomItem) {
                chatRoomItemList.add(chatRoomItem);
                if (remaining.decrementAndGet() == 0) {
                    callback.onSuccess(chatRoomItemList);
                }
            }

            private ChatRoomItem createItem(String uid, String name, DataSnapshot lastMessage) {
                return new ChatRoomItem(uid, false, name, null, getString(lastMessage, "message"), getTimestamp(lastMessage));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    // 형식이 다른 데이터 하나 때문에 목록 전체가 죽지 않도록 타입을 확인하고 읽는다
    @Nullable
    private static String getString(DataSnapshot dataSnapshot, String path) {
        Object value = dataSnapshot.child(path).getValue();

        return value instanceof String ? (String) value : null;
    }

    private static long getTimestamp(DataSnapshot dataSnapshot) {
        Object value = dataSnapshot.child("timestamp").getValue();

        return value instanceof Number ? ((Number) value).longValue() : 0;
    }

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

    // 1:1 채팅방에서 내 쪽 대화만 지운다. 상대방 쪽(Messages/{상대}/{나})은 건드리지 않는다
    public void leaveChatRoom(String currentUserUid, String receiver, Callback callback) {
        // 빈 경로로 지우면 상위 노드가 통째로 지워진다
        if (!TextUtils.isEmpty(currentUserUid) && !TextUtils.isEmpty(receiver)) {
            callback.onLoading();
            mDatabaseReference.child(currentUserUid).child(receiver).removeValue(new DatabaseReference.CompletionListener() {
                @Override
                public void onComplete(@Nullable DatabaseError databaseError, @NonNull DatabaseReference databaseReference) {
                    if (databaseError == null) {
                        callback.onSuccess(null);
                    } else {
                        callback.onFailure(databaseError.toException());
                    }
                }
            });
        } else {
            callback.onFailure(new Exception("채팅 대상 정보가 없습니다."));
        }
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
