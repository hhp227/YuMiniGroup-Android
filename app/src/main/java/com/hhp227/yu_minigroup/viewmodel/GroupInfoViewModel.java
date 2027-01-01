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
import com.hhp227.yu_minigroup.data.UserRepository;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.DateUtil;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.HashMap;
import java.util.Map;

public class GroupInfoViewModel extends ViewModel {
    public static final int TYPE_REQUEST = 0;

    public static final int TYPE_CANCEL = 1;

    public final Integer mButtonType, mMemberCount;

    public final String mGroupId, mGroupName, mGroupImage, mGroupInfo, mGroupDesc, mJoinType, mCreatedDate, mKey;

    private static final String TAG = GroupInfoViewModel.class.getSimpleName(), LOADING = "loading", JOIN_TYPE = "joinType", MESSAGE = "message", AUTHOR = "author";

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final UserRepository mUserRepository;

    private final SavedStateHandle mSavedStateHandle;

    public GroupInfoViewModel(SavedStateHandle savedStateHandle, UserRepository userRepository) {
        mUserRepository = userRepository;

        Long timestamp = savedStateHandle.get("timestamp");
        mSavedStateHandle = savedStateHandle;
        mGroupId = savedStateHandle.get("grp_id");
        mGroupName = savedStateHandle.get("grp_nm");
        mGroupImage = savedStateHandle.get("img");
        mGroupInfo = savedStateHandle.get("info");
        mGroupDesc = savedStateHandle.get("desc");
        mJoinType = savedStateHandle.get("type");
        mButtonType = savedStateHandle.get("btn_type");
        mMemberCount = savedStateHandle.get("member_cnt");
        mCreatedDate = timestamp != null && timestamp > 0 ? DateUtil.getShortDateString(timestamp) : null;
        mKey = savedStateHandle.get("key");
        fetchAuthorName(savedStateHandle.get("author_uid"));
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

    public LiveData<String> getAuthor() {
        return mSavedStateHandle.getLiveData(AUTHOR);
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
     * 그룹에 저장된 운영자 이름은 만들 당시의 값이라 지금 이름으로 바꿔 보여준다. 읽지 못하면 저장된 이름을 그대로 둔다.
     */
    private void fetchAuthorName(String authorUid) {
        if (authorUid != null && !authorUid.isEmpty()) {
            mUserRepository.getUserName(authorUid, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    String name = (String) data;

                    if (name != null && !name.isEmpty()) {
                        mSavedStateHandle.set(AUTHOR, name);
                    }
                }

                @Override
                public void onFailure(Throwable throwable) {
                    Log.e(TAG, "운영자 이름 불러오기 실패", throwable);
                }

                @Override
                public void onLoading() {
                }
            });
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
                    childUpdates.put("Groups/" + mKey + "/joinTimes/" + uid, ServerValue.TIMESTAMP);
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

    /**
     * 신청할 때와 같이 내 항목만 지운다. 그룹이 이미 폐쇄되었더라도 내 목록에 남은 기록은 정리한다.
     */
    private void deleteUserInGroupFromFirebase() {
        final DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();
        final String uid = mPreferenceManager.getUser().getUid();

        databaseReference.child("Groups").child(mKey).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                GroupItem groupItem = dataSnapshot.getValue(GroupItem.class);
                Map<String, Object> childUpdates = new HashMap<>();

                childUpdates.put("UserGroupList/" + uid + "/" + mKey, null);
                if (groupItem != null && groupItem.getMembers() != null && groupItem.getMembers().containsKey(uid)) {
                    childUpdates.put("Groups/" + mKey + "/members/" + uid, null);
                    childUpdates.put("Groups/" + mKey + "/joinTimes/" + uid, null);
                    childUpdates.put("Groups/" + mKey + "/memberCount", groupItem.getMembers().size() - 1);
                }
                databaseReference.updateChildren(childUpdates)
                        .addOnSuccessListener(unused -> {
                            setLoading(false);
                            setType(TYPE_CANCEL);
                            setMessage("신청취소");
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "신청취소 실패", e);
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
}
