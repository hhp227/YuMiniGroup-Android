package com.hhp227.yu_minigroup.data.remote;

import android.text.TextUtils;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.firebase.database.*;
import com.hhp227.yu_minigroup.dto.MemberItem;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class UserRemoteDataSource {
    private String mGroupKey;

    private String mLastKey = null; // 마지막으로 가져온 데이터의 키

    private boolean mStopRequestMore = false;

    public UserRemoteDataSource() {
    }

    public UserRemoteDataSource(String mGroupKey) {
        this.mGroupKey = mGroupKey;
    }

    /**
     * LMS 서버가 닫혀 회원관리 목록을 긁어올 수 없으므로 Groups/{key}의 멤버를 읽어 채운다.
     * members의 값이 false면 가입 신청중(가입대기)이고, 그룹을 만든 사람(authorUid)을 관리자로 표시한다.
     */
    public void getManagedMemberList(String groupKey, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");

        callback.onLoading();
        databaseReference.child(groupKey).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                String authorUid = dataSnapshot.child("authorUid").getValue(String.class);
                Map<String, Boolean> members = new LinkedHashMap<>();

                for (DataSnapshot snapshot : dataSnapshot.child("members").getChildren()) {
                    if (snapshot.getKey() != null) {
                        members.put(snapshot.getKey(), Boolean.TRUE.equals(snapshot.getValue(Boolean.class)));
                    }
                }
                fetchManagedMembers(members, authorUid, callback);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    public boolean isStopRequestMore() {
        return mStopRequestMore;
    }

    public void setLastKey(String lastKey) {
        this.mLastKey = lastKey;
        if (lastKey == null) {
            mStopRequestMore = false; // 새로고침 시 페이징 재개
        }
    }

    /**
     * LMS 서버가 닫혀 멤버 목록을 긁어올 수 없으므로 Groups/{key}/members에서 가입한 uid를 읽어 채운다.
     * members의 값이 false면 가입 신청중이므로 멤버가 아니다.
     */
    public void getUserList(int limit, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Groups");
        Query query = databaseReference.child(mGroupKey).child("members").orderByKey().limitToLast(limit);

        if (mLastKey != null) {
            query = query.endBefore(mLastKey);
        }
        callback.onLoading();
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                String newLastKey = null;
                List<String> uidList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    String key = snapshot.getKey();
                    Boolean value = snapshot.getValue(Boolean.class);

                    if (newLastKey == null) {
                        newLastKey = key; // 이 페이지에서 가장 앞선 키 - 다음 페이지는 이 키 앞을 읽는다
                    }
                    if (key != null && Boolean.TRUE.equals(value)) {
                        uidList.add(0, key);
                    }
                }
                if (newLastKey == null) {
                    mStopRequestMore = true;
                }
                mLastKey = newLastKey; // 다음 페이지 요청을 위해 키 업데이트
                fetchMemberNames(uidList, callback);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
                Log.e("파이어베이스", databaseError.getMessage());
            }
        });
    }

    /**
     * 가입 신청을 승인한다. 신청 시 false로 기록한 두 곳(Groups/{key}/members, UserGroupList/{uid})을 한 번에 true로 바꾼다.
     * memberCount는 신청할 때 이미 늘어났으므로 그대로 둔다.
     */
    public void approveMember(String groupKey, String uid, Callback callback) {
        Map<String, Object> childUpdates = new HashMap<String, Object>() {
            {
                put("Groups/" + groupKey + "/members/" + uid, true);
                put("UserGroupList/" + uid + "/" + groupKey, true);
            }
        };

        updatePendingMember(groupKey, uid, childUpdates, callback);
    }

    /**
     * 가입 신청을 거절한다. 신청 기록을 두 곳 모두 지우고, 신청할 때 늘어난 memberCount를 하나 줄인다.
     */
    public void rejectMember(String groupKey, String uid, Callback callback) {
        Map<String, Object> childUpdates = new HashMap<String, Object>() {
            {
                put("Groups/" + groupKey + "/members/" + uid, null);
                put("UserGroupList/" + uid + "/" + groupKey, null);
                put("Groups/" + groupKey + "/memberCount", ServerValue.increment(-1));
            }
        };

        updatePendingMember(groupKey, uid, childUpdates, callback);
    }

    /**
     * 화면을 띄운 뒤 신청자가 취소했거나 다른 관리자가 먼저 처리했을 수 있으므로, 아직 가입대기일 때만 반영한다.
     */
    private void updatePendingMember(String groupKey, String uid, Map<String, Object> childUpdates, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();

        callback.onLoading();
        databaseReference.child("Groups").child(groupKey).child("members").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (Boolean.FALSE.equals(dataSnapshot.getValue(Boolean.class))) {
                    databaseReference.updateChildren(childUpdates)
                            .addOnSuccessListener(unused -> callback.onSuccess(uid))
                            .addOnFailureListener(callback::onFailure);
                } else {
                    callback.onFailure(new IllegalStateException("이미 처리되었거나 취소된 신청입니다."));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    /**
     * 회원관리 화면용 — 이름과 함께 학과(없으면 이메일)와 구분(관리자/가입대기/회원)을 채운다.
     * 관리자, 가입대기, 회원 순으로 두고 같은 구분 안에서는 이름순.
     */
    private void fetchManagedMembers(Map<String, Boolean> members, String authorUid, Callback callback) {
        List<String> uidList = new ArrayList<>(members.keySet());

        if (!uidList.isEmpty()) {
            DatabaseReference usersReference = FirebaseDatabase.getInstance().getReference("Users");
            MemberItem[] memberItems = new MemberItem[uidList.size()];
            AtomicInteger remaining = new AtomicInteger(uidList.size());

            for (int i = 0; i < uidList.size(); i++) {
                final int index = i;
                final String uid = uidList.get(i);
                final boolean pending = !Boolean.TRUE.equals(members.get(uid));
                final String division = uid.equals(authorUid) ? "관리자" : pending ? "가입대기" : "회원";

                usersReference.child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                        String department = dataSnapshot.child("department").getValue(String.class);

                        // 학과는 종합정보시스템에서 받아온 계정에만 있으므로, 없으면 이메일을 대신 보여준다
                        complete(resolveName(dataSnapshot, uid), department != null ? department : dataSnapshot.child("email").getValue(String.class));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        complete(uid, null); // 이름을 못 읽어도 멤버 자체는 보여준다
                    }

                    private void complete(String name, String dept) {
                        memberItems[index] = new MemberItem(uid, name, null, null, dept, division, null);
                        memberItems[index].pending = pending;
                        if (remaining.decrementAndGet() == 0) {
                            List<MemberItem> memberItemList = new ArrayList<>(Arrays.asList(memberItems));

                            memberItemList.sort((a, b) -> {
                                int rankA = a.uid.equals(authorUid) ? 0 : a.pending ? 1 : 2;
                                int rankB = b.uid.equals(authorUid) ? 0 : b.pending ? 1 : 2;

                                return rankA != rankB ? Integer.compare(rankA, rankB) : a.name.compareTo(b.name);
                            });
                            callback.onSuccess(memberItemList);
                        }
                    }
                });
            }
        } else {
            callback.onSuccess(new ArrayList<MemberItem>());
        }
    }

    /**
     * uid만으로는 화면에 이름을 못 쓰므로 Users/{uid}를 하나씩 읽어 채운다.
     * 모든 조회가 끝나야 목록 순서가 보장되므로 남은 개수를 세어 마지막에 한 번만 콜백한다.
     */
    private void fetchMemberNames(List<String> uidList, Callback callback) {
        if (!uidList.isEmpty()) {
            DatabaseReference usersReference = FirebaseDatabase.getInstance().getReference("Users");
            MemberItem[] memberItems = new MemberItem[uidList.size()];
            AtomicInteger remaining = new AtomicInteger(uidList.size());

            for (int i = 0; i < uidList.size(); i++) {
                final int index = i;
                final String uid = uidList.get(i);

                usersReference.child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                        complete(resolveName(dataSnapshot, uid));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        complete(uid); // 이름을 못 읽어도 멤버 자체는 보여준다
                    }

                    private void complete(String name) {
                        memberItems[index] = new MemberItem(uid, name, null);
                        if (remaining.decrementAndGet() == 0) {
                            callback.onSuccess(new ArrayList<>(Arrays.asList(memberItems)));
                        }
                    }
                });
            }
        } else {
            callback.onSuccess(new ArrayList<MemberItem>());
        }
    }

    /**
     * Users/{uid}에 저장된 이름. 클라이언트마다 저장 포맷이 달라(iOS는 name을 넣고, 구버전 안드로이드는
     * FirebaseUser를 통째로 넣어 name이 없다) 이메일 아이디 → uid 순으로 물러난다.
     */
    private static String resolveName(DataSnapshot dataSnapshot, String uid) {
        String name = dataSnapshot.child("name").getValue(String.class);

        if (!TextUtils.isEmpty(name)) {
            return name;
        }
        String email = dataSnapshot.child("email").getValue(String.class);

        if (!TextUtils.isEmpty(email) && email.contains("@")) {
            return email.substring(0, email.indexOf("@"));
        }
        return uid;
    }
}
