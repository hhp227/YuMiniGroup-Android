package com.hhp227.yu_minigroup.viewmodel;

import android.util.Log;
import android.webkit.CookieManager;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.remote.UserRemoteDataSource;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.HashMap;
import java.util.Map;

public class GroupInfoViewModel extends ViewModel {
    public static final int TYPE_REQUEST = 0;

    public static final int TYPE_CANCEL = 1;

    public final Integer mButtonType;

    public final String mGroupId, mGroupName, mGroupImage, mGroupInfo, mGroupDesc, mJoinType, mKey;

    private static final String TAG = GroupInfoViewModel.class.getSimpleName(), LOADING = "loading", JOIN_TYPE = "joinType", MESSAGE = "message";

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final SavedStateHandle mSavedStateHandle;

    public GroupInfoViewModel(SavedStateHandle savedStateHandle) {
        mSavedStateHandle = savedStateHandle;
        mGroupId = savedStateHandle.get("grp_id");
        mGroupName = savedStateHandle.get("grp_nm");
        mGroupImage = savedStateHandle.get("img");
        mGroupInfo = savedStateHandle.get("info");
        mGroupDesc = savedStateHandle.get("desc");
        mJoinType = savedStateHandle.get("type");
        mButtonType = savedStateHandle.get("btn_type");
        mKey = savedStateHandle.get("key");
    }

    public void setLoading(boolean bool) {
        mSavedStateHandle.set(LOADING, bool);
    }

    public LiveData<Boolean> isLoading() {
        return mSavedStateHandle.getLiveData(LOADING);
    }

    public void setType(int type) {
        mSavedStateHandle.set(JOIN_TYPE, type);
    }

    public LiveData<Integer> getType() {
        return mSavedStateHandle.getLiveData(JOIN_TYPE);
    }

    public void setMessage(String message) {
        mSavedStateHandle.set(MESSAGE, message);
    }

    public LiveData<String> getMessage() {
        return mSavedStateHandle.getLiveData(MESSAGE);
    }

    public void sendRequest() {
        setLoading(true);
        if (mButtonType == TYPE_REQUEST) {
            insertGroupToFirebase();
        } else if (mButtonType == TYPE_CANCEL) {
            deleteUserInGroupFromFirebase();
        }
    }

    /**
     * 그룹을 통째로 다시 쓰지 않고 내 항목만 갱신해 다른 멤버의 기록을 지우지 않는다.
     * 이미 신청했거나 승인된 그룹에 다시 신청해도 안전해야 한다.
     */
    private void insertGroupToFirebase() {
        final DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();
        final String uid = mPreferenceManager.getUser().getUid();

        databaseReference.child("Groups").child(mKey).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                GroupItem groupItem = dataSnapshot.getValue(GroupItem.class);

                if (groupItem == null) {
                    setLoading(false);
                    setMessage("그룹 정보를 찾을 수 없습니다.");
                    return;
                }
                Map<String, Boolean> members = groupItem.getMembers() != null ? groupItem.getMembers() : new HashMap<>();
                boolean isJoined = Boolean.TRUE.equals(members.get(uid)); // 그 사이 승인되었다면 승인 대기로 되돌리지 않는다
                boolean isApproved = isJoined || "0".equals(mJoinType);
                Map<String, Object> childUpdates = new HashMap<>();

                members.put(uid, isApproved);
                childUpdates.put("Groups/" + mKey + "/members/" + uid, isApproved);
                childUpdates.put("Groups/" + mKey + "/memberCount", members.size());
                childUpdates.put("UserGroupList/" + uid + "/" + mKey, isApproved);
                if (!isJoined) {
                    // 자동가입이면 가입 시각, 승인제면 신청 시각 (승인할 때 다시 갱신된다)
                    childUpdates.put(UserRemoteDataSource.JOIN_TIMES + "/" + mKey + "/" + uid, ServerValue.TIMESTAMP);
                }
                databaseReference.updateChildren(childUpdates)
                        .addOnSuccessListener(unused -> {
                            setLoading(false);
                            setType(TYPE_REQUEST);
                            setMessage("신청완료");
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "가입신청 실패", e);
                            setLoading(false);
                            setMessage(e.getMessage());
                        });
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                Log.e(TAG, "파이어베이스 데이터 불러오기 실패", databaseError.toException());
                setLoading(false);
                setMessage(databaseError.getMessage());
            }
        });
    }

    private void deleteUserInGroupFromFirebase() {
        DatabaseReference userGroupListReference = FirebaseDatabase.getInstance().getReference("UserGroupList");
        final DatabaseReference groupsReference = FirebaseDatabase.getInstance().getReference("Groups");

        groupsReference.child(mKey).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                GroupItem groupItem = dataSnapshot.getValue(GroupItem.class);

                if (groupItem != null) {
                    if (groupItem.getMembers() != null && groupItem.getMembers().containsKey(mPreferenceManager.getUser().getUid())) {
                        Map<String, Boolean> members = groupItem.getMembers();

                        members.remove(mPreferenceManager.getUser().getUid());
                        groupItem.setMembers(members);
                        groupItem.setMemberCount(members.size());
                    }
                }
                groupsReference.child(mKey).setValue(groupItem);
                setLoading(false);
                setType(TYPE_CANCEL);
                setMessage("신청취소");
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                Log.e(TAG, "파이어베이스 데이터 불러오기 실패", databaseError.toException());
                setLoading(false);
                setMessage(databaseError.getMessage());
            }
        });
        userGroupListReference.child(mPreferenceManager.getUser().getUid()).child(mKey).removeValue();
        joinTimeReference().removeValue();
    }

    private DatabaseReference joinTimeReference() {
        return FirebaseDatabase.getInstance().getReference(UserRemoteDataSource.JOIN_TIMES).child(mKey).child(mPreferenceManager.getUser().getUid());
    }
}