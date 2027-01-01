package com.hhp227.yu_minigroup.data.remote;

import android.graphics.Bitmap;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.StorageCleaner;

import java.io.ByteArrayOutputStream;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

public class GroupRemoteDataSource {
    // 가입한 그룹이 없을 때 첫 화면에 띄우는 인기 모임 개수
    private static final int POPULAR_GROUP_LIMIT = 10;

    private String mLastKey = null; // 마지막으로 가져온 데이터의 키

    private boolean mStopRequestMore = false;

    public GroupRemoteDataSource() {
    }

    public boolean isStopRequestMore() {
        return mStopRequestMore;
    }

    public void setLastKey(String lastKey) {
        this.mLastKey = lastKey;
        if (lastKey == null) {
            mStopRequestMore = false; // 처음부터 다시 읽으면(새로고침) 끝 표시도 풀어야 다음 페이지를 이어 읽는다
        }
    }

    public void getJoinedGroupList(User user, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("UserGroupList");
        Query query = databaseReference.child(user.getUid()).orderByValue().equalTo(true);

        callback.onLoading();
        fetchDataTaskFromFirebase(query, user.getUid(), callback);
    }

    /**
     * 이미 가입한 그룹(members 값이 true)은 그룹찾기에 보일 필요가 없으므로 뺀다. 가입 신청중(false)인 그룹은 신청을 취소할 수 있도록 남긴다.
     * 빈 페이지는 목록 끝으로 처리되므로(FindGroupViewModel), 한 페이지가 모두 빠지면 보여줄 그룹이 나오거나 끝에 닿을 때까지 다음 페이지를 이어서 읽는다.
     */
    public void getNotJoinedGroupList(User user, int offset, int limit, Callback callback) {
        callback.onLoading();
        fetchNotJoinedGroupPage(user.getUid(), limit, callback);
    }

    private void fetchNotJoinedGroupPage(String uid, int limit, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");
        Query query = databaseReference.orderByKey().limitToFirst(limit);

        if (mLastKey != null) {
            query = query.startAfter(mLastKey);
        }
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<Map.Entry<String, GroupItem>> groupItemList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    String key = snapshot.getKey();
                    GroupItem value = snapshot.getValue(GroupItem.class);

                    mLastKey = key; // 다음 페이지는 이 페이지의 마지막 키 뒤부터 읽는다
                    if (value != null && (value.getMembers() == null || !Boolean.TRUE.equals(value.getMembers().get(uid)))) {
                        groupItemList.add(new AbstractMap.SimpleEntry<>(key, value));
                    }
                }
                if (dataSnapshot.getChildrenCount() < limit) {
                    mStopRequestMore = true;
                }
                if (groupItemList.isEmpty() && !mStopRequestMore) {
                    fetchNotJoinedGroupPage(uid, limit, callback);
                } else {
                    callback.onSuccess(groupItemList);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    public void getJoinRequestGroupList(User user, int offset, int limit, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("UserGroupList");
        Query query = databaseReference.child(user.getUid()).orderByValue().equalTo(false);

        callback.onLoading();
        fetchDataTaskFromFirebase(query, user.getUid(), callback);
    }

    /**
     * LMS 서버가 닫혀 인기 소모임 목록을 긁어올 수 없으므로 Firebase의 그룹 중 회원수가 많은 순으로 채운다.
     * 가입한 그룹이 하나도 없을 때 첫 화면에 노출되는 목록이다 (GroupMainViewModel 참고).
     *
     * @param cookie LMS 시절 인증 쿠키. Firebase만 쓰므로 사용하지 않지만 상위 계층 계약은 그대로 둔다.
     */
    public void getPopularGroupList(String cookie, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");
        Query query = databaseReference.orderByChild("memberCount").limitToLast(POPULAR_GROUP_LIMIT);

        callback.onLoading();
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<Map.Entry<String, GroupItem>> popularItemList = new ArrayList<>();

                // 정렬 결과는 오름차순으로 오므로 앞쪽에 넣어 회원수가 많은 순으로 뒤집는다.
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    GroupItem value = snapshot.getValue(GroupItem.class);

                    if (value != null) {
                        popularItemList.add(0, new AbstractMap.SimpleEntry<>(snapshot.getKey(), value));
                    }
                }
                callback.onSuccess(popularItemList);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    /**
     * 가입한 그룹이 있을 때 메인화면에 추천하는 모임. 인기 모임과 같은 기준이지만 이미 가입했거나 신청중인 그룹은 뺀다.
     * 빠질 그룹 수만큼 더 읽어 추천이 모자라지 않게 한다.
     */
    public void getRecommendedGroupList(User user, int joinedCount, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");
        Query query = databaseReference.orderByChild("memberCount").limitToLast(POPULAR_GROUP_LIMIT + joinedCount);

        callback.onLoading();
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<Map.Entry<String, GroupItem>> groupItemList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    GroupItem value = snapshot.getValue(GroupItem.class);

                    if (value != null && (value.getMembers() == null || !value.getMembers().containsKey(user.getUid()))) {
                        groupItemList.add(0, new AbstractMap.SimpleEntry<>(snapshot.getKey(), value));
                    }
                }
                callback.onSuccess(new ArrayList<>(groupItemList.subList(0, Math.min(POPULAR_GROUP_LIMIT, groupItemList.size()))));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    /**
     * LMS 서버가 닫혀 그룹 수정 폼을 긁어올 수 없으므로 Firebase의 그룹 정보를 그대로 읽는다.
     * 그룹 설정 화면이 기존 값을 채우는 용도다 (DefaultSettingViewModel 참고).
     */
    public void getGroup(String groupKey, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");

        callback.onLoading();
        databaseReference.child(groupKey).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                GroupItem groupItem = dataSnapshot.getValue(GroupItem.class);

                if (groupItem != null) {
                    callback.onSuccess(groupItem);
                } else {
                    callback.onFailure(new Exception("그룹 정보를 찾을 수 없습니다."));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    public void addGroup(String cookie, User user, Bitmap bitmap, String title, String description, String type, Callback callback) {
        callback.onLoading();
        if (bitmap != null)
            groupImageUpdate(cookie, user, title, description, bitmap, type, callback);
        else {
            insertGroupToFirebase(user, title, description, null, type, callback);
        }
    }

    /**
     * 커버 이미지를 Firebase Storage에 올리고 다운로드 URL을 그룹 정보에 담는다.
     * LMS 서버가 닫혀 기존 이미지 업로드 엔드포인트는 쓸 수 없다.
     */
    private void groupImageUpdate(String cookie, User user, String groupName, String description, Bitmap bitmap, String type, Callback callback) {
        uploadGroupImage(bitmap, imageUrl -> insertGroupToFirebase(user, groupName, description, imageUrl, type, callback), callback);
    }

    /**
     * 그룹 생성과 그룹 설정이 함께 쓰는 커버 업로드. 성공하면 다운로드 URL을 넘긴다.
     */
    private void uploadGroupImage(Bitmap bitmap, OnImageUploaded onImageUploaded, Callback callback) {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        StorageReference storageReference = FirebaseStorage.getInstance()
                .getReference("group_images")
                .child(UUID.randomUUID().toString().replace("-", "").concat(".jpg"));

        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
        storageReference.putBytes(byteArrayOutputStream.toByteArray())
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        throw task.getException();
                    }
                    return storageReference.getDownloadUrl();
                })
                .addOnSuccessListener(uri -> onImageUploaded.onImageUploaded(uri.toString()))
                .addOnFailureListener(e -> {
                    Log.e("GroupRemoteDataSource", "그룹 이미지 업로드 실패", e);
                    callback.onFailure(e);
                });
    }

    private interface OnImageUploaded {
        void onImageUploaded(String imageUrl);
    }

    /**
     * LMS 서버가 닫혀 그룹 수정 엔드포인트를 쓸 수 없으므로 Firebase에 바로 반영한다.
     * 커버를 새로 골랐으면 Storage에 올린 뒤 그 URL까지 함께 갱신한다.
     */
    public void setGroup(String cookie, String groupKey, String groupId, String groupName, String description, String joinType, Bitmap bitmap, Callback callback) {
        GroupItem groupItem = new GroupItem();

        groupItem.setId(groupId);
        groupItem.setName(groupName);
        groupItem.setDescription(description);
        groupItem.setJoinType(joinType);
        callback.onLoading();
        if (bitmap != null) {
            uploadGroupImage(bitmap, imageUrl -> {
                groupItem.setImage(imageUrl);
                updateGroupDataToFirebase(groupKey, groupItem, callback);
            }, callback);
        } else {
            updateGroupDataToFirebase(groupKey, groupItem, callback);
        }
    }

    /**
     * 폐쇄/탈퇴. 콜백을 받은 화면이 곧바로 목록을 다시 읽으므로, 삭제가 서버에 반영된 뒤에 성공을 알린다.
     */
    public void removeGroup(User user, boolean isAdmin, String key, Callback callback) {
        final DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();

        callback.onLoading();
        databaseReference.child("Groups").child(key).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot groupSnapshot) {
                if (isAdmin) {
                    closeGroup(user, key, groupSnapshot, callback);
                } else {
                    leaveGroup(user, key, groupSnapshot, callback);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    private void closeGroup(User user, String key, DataSnapshot groupSnapshot, Callback callback) {
        final DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();

        databaseReference.child("Articles").child(key).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                GroupItem groupItem = groupSnapshot.getValue(GroupItem.class);
                List<String> articleImageList = new ArrayList<>();
                Map<String, Object> childUpdates = new HashMap<>();

                childUpdates.put("Groups/" + key, null);
                childUpdates.put("Articles/" + key, null);
                childUpdates.put("UserGroupList/" + user.getUid() + "/" + key, null);
                for (DataSnapshot snapshot : groupSnapshot.child("members").getChildren()) {
                    childUpdates.put("UserGroupList/" + snapshot.getKey() + "/" + key, null);
                }
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    ArticleItem articleItem = snapshot.getValue(ArticleItem.class);

                    childUpdates.put("Replys/" + snapshot.getKey(), null);
                    if (articleItem != null && articleItem.getImages() != null) {
                        articleImageList.addAll(articleItem.getImages());
                    }
                }
                databaseReference.updateChildren(childUpdates)
                        .addOnSuccessListener(unused -> {
                            // 글과 그룹이 사라졌으니 참조를 잃은 이미지도 함께 정리한다.
                            StorageCleaner.delete(articleImageList);
                            StorageCleaner.delete(groupItem != null ? groupItem.getImage() : null);
                            databaseReference.child("Schedules").child(key).removeValue();
                            databaseReference.child("Messages").child("reads").child(key).removeValue();
                            callback.onSuccess(true);
                        })
                        .addOnFailureListener(callback::onFailure);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    private void leaveGroup(User user, String key, DataSnapshot groupSnapshot, Callback callback) {
        GroupItem groupItem = groupSnapshot.getValue(GroupItem.class);
        Map<String, Object> childUpdates = new HashMap<>();

        childUpdates.put("UserGroupList/" + user.getUid() + "/" + key, null);
        // 그룹을 통째로 다시 쓰지 않고 내 항목만 지워 다른 멤버의 기록을 건드리지 않는다
        if (groupItem != null && groupItem.getMembers() != null && groupItem.getMembers().containsKey(user.getUid())) {
            childUpdates.put("Groups/" + key + "/members/" + user.getUid(), null);
            childUpdates.put("Groups/" + key + "/joinTimes/" + user.getUid(), null);
            childUpdates.put("Groups/" + key + "/memberCount", groupItem.getMembers().size() - 1);
        }
        FirebaseDatabase.getInstance().getReference().updateChildren(childUpdates)
                .addOnSuccessListener(unused -> callback.onSuccess(true))
                .addOnFailureListener(callback::onFailure);
    }

    /**
     * 내 그룹 키를 읽은 뒤 그룹 정보를 하나씩 조회하고, 모든 조회가 끝나면 한 번만 콜백한다.
     * 응답이 도착한 순서와 무관하게 키 순서를 유지하고, 이미 삭제된 그룹은 건너뛴다. 하나도 읽지 못했을 때만 실패로 처리한다.
     * admin은 사용자마다 다른 값이라 Groups에 저장하지 않으므로(GroupItem 참고), 읽을 때 그룹을 만든 사람(authorUid)인지로 채운다.
     */
    private void fetchDataTaskFromFirebase(Query query, final String uid, Callback callback) {
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                List<String> keyList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    keyList.add(snapshot.getKey());
                }
                fetchGroupList(keyList, uid, callback);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    private void fetchGroupList(List<String> keyList, String uid, Callback callback) {
        if (!keyList.isEmpty()) {
            DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");
            Map<String, GroupItem> groupItemMap = new HashMap<>();
            AtomicInteger remaining = new AtomicInteger(keyList.size());

            for (String key : keyList) {
                databaseReference.child(key).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                        Exception exception = null;

                        try {
                            GroupItem value = dataSnapshot.getValue(GroupItem.class);

                            if (value != null) {
                                value.setAdmin(uid != null && uid.equals(value.getAuthorUid()));
                                groupItemMap.put(key, value);
                            }
                        } catch (Exception e) {
                            Log.e("GroupRemoteDataSource", "그룹 형식 오류: " + key, e);
                            exception = e;
                        }
                        complete(exception);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        complete(databaseError.toException());
                    }

                    private void complete(Exception exception) {
                        if (remaining.decrementAndGet() == 0) {
                            if (groupItemMap.isEmpty() && exception != null) {
                                callback.onFailure(exception);
                            } else {
                                List<Map.Entry<String, Object>> groupItemList = new ArrayList<>();

                                for (String key : keyList) {
                                    if (groupItemMap.containsKey(key)) {
                                        groupItemList.add(new AbstractMap.SimpleEntry<>(key, groupItemMap.get(key)));
                                    }
                                }
                                callback.onSuccess(groupItemList);
                            }
                        }
                    }
                });
            }
        } else {
            callback.onSuccess(new ArrayList<Map.Entry<String, Object>>());
        }
    }

    private void insertGroupToFirebase(User user, String groupName, String description, String imageUrl, String type, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();
        long timestamp = System.currentTimeMillis();
        Map<String, Boolean> members = new HashMap<>();
        Map<String, Long> joinTimes = new HashMap<>();
        GroupItem groupItem = new GroupItem();
        Map<String, Object> childUpdates = new HashMap<>();
        String key = databaseReference.push().getKey();

        members.put(user.getUid(), true);
        joinTimes.put(user.getUid(), timestamp);
        groupItem.setId(key);
        groupItem.setTimestamp(timestamp);
        groupItem.setAuthor(user.getName());
        groupItem.setAuthorUid(user.getUid());
        // 커버가 없으면 null로 두고 표시 단계의 placeholder에 맡긴다 (LMS의 기본 이미지 URL은 서버가 닫혀 로드되지 않는다)
        groupItem.setImage(imageUrl);
        groupItem.setName(groupName);
        groupItem.setDescription(description);
        groupItem.setJoinType(type);
        groupItem.setMembers(members);
        groupItem.setJoinTimes(joinTimes);
        groupItem.setMemberCount(members.size());
        childUpdates.put("Groups/" + key, groupItem);
        childUpdates.put("UserGroupList/" + user.getUid() + "/" + key, true);
        databaseReference.updateChildren(childUpdates);
        callback.onSuccess(new AbstractMap.SimpleEntry<>(key, groupItem));
    }

    private void updateGroupDataToFirebase(String groupKey, GroupItem newGroupItem, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");
        Query query = databaseReference.child(groupKey);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                GroupItem groupItem = dataSnapshot.getValue(GroupItem.class);

                if (groupItem != null) {
                    // 커버는 매번 새 UUID 파일로 올라가므로, 교체된 경우 이전 파일을 지워야 고아가 남지 않는다.
                    final String oldImage = groupItem.getImage();
                    final String newImage = newGroupItem.getImage();

                    // 그 사이 일어난 가입/탈퇴를 되돌리지 않도록 바뀐 항목만 갱신한다
                    Map<String, Object> childUpdates = new HashMap<>();

                    childUpdates.put("name", newGroupItem.getName());
                    childUpdates.put("description", newGroupItem.getDescription());
                    childUpdates.put("joinType", newGroupItem.getJoinType());
                    // 커버를 새로 고른 경우에만 교체하고, 아니면 기존 이미지를 유지한다
                    if (newImage != null) {
                        childUpdates.put("image", newImage);
                    } else {
                        newGroupItem.setImage(oldImage);
                    }
                    query.getRef().updateChildren(childUpdates, (error, reference) -> {
                        // 갱신이 반영된 뒤에만 이전 커버를 정리한다.
                        if (error == null && newImage != null && !newImage.equals(oldImage)) {
                            StorageCleaner.delete(oldImage);
                        }
                    });
                }
                callback.onSuccess(newGroupItem);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }
}
