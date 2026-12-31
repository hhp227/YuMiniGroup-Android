package com.hhp227.yu_minigroup.data.remote;

import android.net.Uri;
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
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.hhp227.yu_minigroup.dto.ChatRoomItem;
import com.hhp227.yu_minigroup.dto.LocalFile;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.dto.ReadStatus;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class ChatRemoteDataSource {
    // 채팅 목록에서 안 읽은 메시지를 세는 범위. 화면에는 99+까지만 표시한다
    private static final int UNREAD_LIMIT = 100;

    // 기본값(10분)이면 연결이 끊겼을 때 전송 중 상태가 너무 오래 이어진다
    private static final long MAX_UPLOAD_RETRY_MILLIS = 60 * 1000;

    private final DatabaseReference mDatabaseReference = FirebaseDatabase.getInstance().getReference("Messages");

    private Query mNewMessageQuery;

    private ChildEventListener mNewMessageListener;

    // 어디까지 읽었는지 기록한다. reads는 채팅방이 아니라 읽음 기록을 모아 둔 칸이다.
    // 그 아래는 메시지와 같은 방식으로 그룹은 {그룹 key}/{읽은 사람}, 1:1은 {읽은 사람}/{상대}다
    private final DatabaseReference mReadReference = mDatabaseReference.child("reads");

    private final Map<DatabaseReference, ValueEventListener> mReadStatusListeners = new HashMap<>();

    // 채팅 목록이 구독 중인 리스너를 떼는 작업. 그룹 채팅방은 그룹 key별로, 나머지는 따로 모은다
    private final List<Runnable> mChatRoomListRemovers = new ArrayList<>();

    private final Map<String, List<Runnable>> mGroupChatRoomRemovers = new HashMap<>();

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

    /**
     * 채팅 목록에 보이는 내용(새 메시지, 읽음 기록, 그룹 정보, 가입한 그룹)이 바뀔 때마다 onChange를 부른다. 구독을 시작한 직후에도 불린다.
     * fetchChatRoomList가 읽는 곳을 그대로 구독하므로, 구독 중에 목록을 다시 읽으면 서버에 새로 요청하지 않고 받아 둔 데이터를 쓴다.
     */
    public void observeChatRoomList(String currentUserUid, Runnable onChange) {
        Query groupListQuery = FirebaseDatabase.getInstance().getReference("UserGroupList").child(currentUserUid).orderByValue().equalTo(true);

        removeChatRoomListObserver();
        addChangeListener(mDatabaseReference.child(currentUserUid), onChange, mChatRoomListRemovers);
        addChangeListener(mReadReference.child(currentUserUid), onChange, mChatRoomListRemovers);
        addValueListener(groupListQuery, new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                Set<String> groupKeys = new HashSet<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    groupKeys.add(snapshot.getKey());
                }
                updateGroupChatRoomObservers(currentUserUid, groupKeys, onChange);
                onChange.run();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
            }
        }, mChatRoomListRemovers);
    }

    public void removeChatRoomListObserver() {
        for (Runnable remover : mChatRoomListRemovers) {
            remover.run();
        }
        for (List<Runnable> removers : mGroupChatRoomRemovers.values()) {
            for (Runnable remover : removers) {
                remover.run();
            }
        }
        mChatRoomListRemovers.clear();
        mGroupChatRoomRemovers.clear();
    }

    // 새로 가입한 그룹은 구독하고 탈퇴한 그룹은 구독을 끊는다
    private void updateGroupChatRoomObservers(String currentUserUid, Set<String> groupKeys, Runnable onChange) {
        for (String groupKey : new ArrayList<>(mGroupChatRoomRemovers.keySet())) {
            if (!groupKeys.contains(groupKey)) {
                for (Runnable remover : mGroupChatRoomRemovers.remove(groupKey)) {
                    remover.run();
                }
            }
        }
        for (String groupKey : groupKeys) {
            if (!mGroupChatRoomRemovers.containsKey(groupKey)) {
                List<Runnable> removers = new ArrayList<>();

                addChangeListener(mDatabaseReference.child(groupKey).orderByKey().limitToLast(UNREAD_LIMIT), onChange, removers);
                addChangeListener(FirebaseDatabase.getInstance().getReference("Groups").child(groupKey), onChange, removers);
                addChangeListener(mReadReference.child(groupKey).child(currentUserUid), onChange, removers);
                mGroupChatRoomRemovers.put(groupKey, removers);
            }
        }
    }

    // 읽지 못하는 곳이 있어도 목록 자체는 fetchChatRoomList가 처리하므로 실패는 알리지 않는다
    private void addChangeListener(Query query, Runnable onChange, List<Runnable> removers) {
        addValueListener(query, new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                onChange.run();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
            }
        }, removers);
    }

    private void addValueListener(Query query, ValueEventListener listener, List<Runnable> removers) {
        removers.add(() -> query.removeEventListener(listener));
        query.addValueEventListener(listener);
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
                        fetchGroupChatRoom(currentUserUid, snapshot.getKey(), new Callback() {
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
    private void fetchGroupChatRoom(String currentUserUid, String groupKey, Callback callback) {
        mDatabaseReference.child(groupKey).orderByKey().limitToLast(UNREAD_LIMIT).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot messageSnapshot) {
                DataSnapshot lastMessage = null;

                for (DataSnapshot snapshot : messageSnapshot.getChildren()) {
                    lastMessage = snapshot;
                }
                String message = lastMessage != null ? getString(lastMessage, "message") : null;
                long timestamp = lastMessage != null ? getTimestamp(lastMessage) : 0;

                FirebaseDatabase.getInstance().getReference("Groups").child(groupKey).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot groupSnapshot) {
                        String name = getString(groupSnapshot, "name");

                        if (name != null) {
                            Object joinTime = groupSnapshot.child("joinTimes").child(currentUserUid).getValue();

                            mReadReference.child(groupKey).child(currentUserUid).addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot readSnapshot) {
                                    String lastReadKey = readSnapshot.getValue() instanceof String ? (String) readSnapshot.getValue() : null;

                                    complete(countUnread(messageSnapshot, currentUserUid, joinTime instanceof Number ? ((Number) joinTime).longValue() : 0, lastReadKey));
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError databaseError) {
                                    complete(0); // 읽음 기록을 못 읽어도 채팅방 자체는 보여준다
                                }

                                private void complete(int unreadCount) {
                                    callback.onSuccess(new ChatRoomItem(groupKey, true, name, getString(groupSnapshot, "image"), message, timestamp, unreadCount));
                                }
                            });
                        } else {
                            callback.onSuccess(null);
                        }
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

    private void fetchDirectChatRoomList(String currentUserUid, Callback callback) {
        mReadReference.child(currentUserUid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                fetchDirectChatRoomList(currentUserUid, dataSnapshot, callback);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                fetchDirectChatRoomList(currentUserUid, null, callback);
            }
        });
    }

    // 상대방 이름은 상대방이 보낸 가장 최근 메시지에서 찾고, 내가 보낸 메시지만 있으면 Users에서 읽는다.
    // 읽음 기록을 못 읽었으면 readSnapshot이 null이고 안 읽은 메시지 수를 표시하지 않는다
    private void fetchDirectChatRoomList(String currentUserUid, @Nullable DataSnapshot readSnapshot, Callback callback) {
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
                        final int unreadCount = readSnapshot != null ? countUnread(snapshot, currentUserUid, 0, getString(readSnapshot, uid)) : 0;

                        // 자식이 있는 노드만 읽히므로 메시지는 항상 하나 이상 있다
                        if (name != null) {
                            complete(createItem(uid, name, message, unreadCount));
                        } else {
                            FirebaseDatabase.getInstance().getReference("Users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot userSnapshot) {
                                    complete(createItem(uid, UserRemoteDataSource.resolveName(userSnapshot, uid), message, unreadCount));
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError databaseError) {
                                    complete(createItem(uid, uid, message, unreadCount)); // 이름을 못 읽어도 채팅방 자체는 보여준다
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

            private ChatRoomItem createItem(String uid, String name, DataSnapshot lastMessage, int unreadCount) {
                return new ChatRoomItem(uid, false, name, null, getString(lastMessage, "message"), getTimestamp(lastMessage), unreadCount);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    private static int countUnread(DataSnapshot messageSnapshot, String currentUserUid, long joinTime, @Nullable String lastReadKey) {
        int count = 0;

        for (DataSnapshot snapshot : messageSnapshot.getChildren()) {
            MessageItem messageItem = new MessageItem(getString(snapshot, "from"), null, null, null, false, getTimestamp(snapshot));

            messageItem.setKey(snapshot.getKey());
            if (ReadStatus.isUnread(messageItem, currentUserUid, joinTime, lastReadKey)) {
                count++;
            }
        }
        return count;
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

    // 참여자들이 어디까지 읽었는지 실시간 수신한다
    public void observeReadStatus(String currentUserUid, String receiver, boolean isGroupChat, Callback callback) {
        Map<String, Long> joinTimes = new HashMap<>();
        Map<String, String> lastReadKeys = new HashMap<>();

        removeReadStatusObserver();
        if (isGroupChat) {
            // 멤버와 읽은 위치를 모두 받은 뒤부터 알린다
            boolean[] isLoaded = new boolean[2];

            addReadStatusListener(FirebaseDatabase.getInstance().getReference("Groups").child(receiver), new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    joinTimes.clear();
                    for (DataSnapshot snapshot : dataSnapshot.child("members").getChildren()) {
                        // 값이 false면 아직 가입 승인을 기다리는 사람이다
                        if (Boolean.TRUE.equals(snapshot.getValue())) {
                            Object joinTime = dataSnapshot.child("joinTimes").child(snapshot.getKey()).getValue();

                            joinTimes.put(snapshot.getKey(), joinTime instanceof Number ? ((Number) joinTime).longValue() : 0L);
                        }
                    }
                    isLoaded[0] = true;
                    if (isLoaded[1]) {
                        callback.onSuccess(new ReadStatus(joinTimes, lastReadKeys));
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError databaseError) {
                    callback.onFailure(databaseError.toException());
                }
            });
            addReadStatusListener(mReadReference.child(receiver), new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    lastReadKeys.clear();
                    for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                        if (snapshot.getValue() instanceof String) {
                            lastReadKeys.put(snapshot.getKey(), (String) snapshot.getValue());
                        }
                    }
                    isLoaded[1] = true;
                    if (isLoaded[0]) {
                        callback.onSuccess(new ReadStatus(joinTimes, lastReadKeys));
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError databaseError) {
                    callback.onFailure(databaseError.toException());
                }
            });
        } else {
            joinTimes.put(receiver, 0L);
            addReadStatusListener(mReadReference.child(receiver).child(currentUserUid), new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    lastReadKeys.clear();
                    if (dataSnapshot.getValue() instanceof String) {
                        lastReadKeys.put(receiver, (String) dataSnapshot.getValue());
                    }
                    callback.onSuccess(new ReadStatus(joinTimes, lastReadKeys));
                }

                @Override
                public void onCancelled(@NonNull DatabaseError databaseError) {
                    callback.onFailure(databaseError.toException());
                }
            });
        }
    }

    private void addReadStatusListener(DatabaseReference databaseReference, ValueEventListener listener) {
        mReadStatusListeners.put(databaseReference, listener);
        databaseReference.addValueEventListener(listener);
    }

    public void removeReadStatusObserver() {
        for (Map.Entry<DatabaseReference, ValueEventListener> entry : mReadStatusListeners.entrySet()) {
            entry.getKey().removeEventListener(entry.getValue());
        }
        mReadStatusListeners.clear();
    }

    // messageKey까지 읽었다고 기록한다
    public void markAsRead(String currentUserUid, String receiver, boolean isGroupChat, String messageKey) {
        DatabaseReference databaseReference = isGroupChat
                ? mReadReference.child(receiver).child(currentUserUid)
                : mReadReference.child(currentUserUid).child(receiver);

        databaseReference.setValue(messageKey);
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
    /**
     * 채팅 이미지를 Storage에 올리고 다운로드 URL을 돌려준다.
     */
    public void addChatImage(String uid, byte[] imageData, Callback callback) {
        StorageReference storageReference = createStorageReference(uid, ".jpg");

        callback.onLoading();
        getDownloadUrl(storageReference, storageReference.putBytes(imageData), callback);
    }

    /**
     * 채팅 파일을 Storage에 올리고 다운로드 URL을 돌려준다.
     */
    public void addChatFile(String uid, LocalFile file, Callback callback) {
        int dotIndex = file.getName().lastIndexOf('.');
        String extension = dotIndex >= 0 ? file.getName().substring(dotIndex) : "";
        StorageReference storageReference = createStorageReference(uid, extension.matches("\\.[A-Za-z0-9]{1,10}") ? extension : "");
        // 브라우저가 파일을 바로 열지 않고 원래 이름으로 내려받게 한다
        StorageMetadata metadata = new StorageMetadata.Builder()
                .setContentType(file.getMimeType())
                .setContentDisposition("attachment; filename*=UTF-8''" + Uri.encode(file.getName()))
                .build();

        callback.onLoading();
        getDownloadUrl(storageReference, storageReference.putFile(file.getUri(), metadata), callback);
    }

    // 새 폴더는 Storage 규칙을 따로 열어야 하므로 이미 쓰고 있는 유저별 이미지 폴더에 올린다
    private StorageReference createStorageReference(String uid, String extension) {
        FirebaseStorage firebaseStorage = FirebaseStorage.getInstance();

        firebaseStorage.setMaxUploadRetryTimeMillis(MAX_UPLOAD_RETRY_MILLIS);
        return firebaseStorage.getReference("article_images")
                .child(uid)
                .child("chat_" + System.currentTimeMillis() + extension);
    }

    private void getDownloadUrl(StorageReference storageReference, UploadTask uploadTask, Callback callback) {
        uploadTask.continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        throw task.getException();
                    }
                    return storageReference.getDownloadUrl();
                })
                .addOnSuccessListener(uri -> callback.onSuccess(uri.toString()))
                .addOnFailureListener(callback::onFailure);
    }

    public String sendMessage(User user, String receiver, boolean isGroupChat, String text) {
        return sendMessage(user, receiver, isGroupChat, createMessageMap(user, text, "text"), null);
    }

    /**
     * 서버가 메시지를 거절하면 callback.onFailure를 부른다.
     */
    public String sendImageMessage(User user, String receiver, boolean isGroupChat, String text, String imageUrl, Callback callback) {
        Map<String, Object> map = createMessageMap(user, text, "image");

        map.put("image", imageUrl);
        return sendMessage(user, receiver, isGroupChat, map, callback);
    }

    /**
     * 서버가 메시지를 거절하면 callback.onFailure를 부른다.
     */
    public String sendFileMessage(User user, String receiver, boolean isGroupChat, String text, LocalFile file, String fileUrl, Callback callback) {
        Map<String, Object> map = createMessageMap(user, text, "file");

        map.put("fileUrl", fileUrl);
        map.put("fileName", file.getName());
        map.put("fileSize", file.getSize());
        return sendMessage(user, receiver, isGroupChat, map, callback);
    }

    private Map<String, Object> createMessageMap(User user, String text, String type) {
        Map<String, Object> map = new HashMap<>();

        map.put("from", user.getUid());
        map.put("name", user.getName());
        map.put("message", text);
        map.put("type", type);
        map.put("seen", false);
        map.put("timestamp", System.currentTimeMillis());
        return map;
    }

    private String sendMessage(User user, String receiver, boolean isGroupChat, Map<String, Object> map, @Nullable Callback callback) {
        DatabaseReference.CompletionListener completionListener = (databaseError, databaseReference) -> {
            if (databaseError != null && callback != null) {
                callback.onFailure(databaseError.toException());
            }
        };

        if (isGroupChat) {
            DatabaseReference messageReference = mDatabaseReference.child(receiver).push();

            messageReference.setValue(map, completionListener);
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
            mDatabaseReference.updateChildren(messageMap, completionListener);
            return pushId;
        }
    }
}
