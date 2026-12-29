package com.hhp227.yu_minigroup.data.remote;

import android.text.TextUtils;
import android.util.Log;
import androidx.annotation.NonNull;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.database.*;
import com.hhp227.yu_minigroup.dto.MemberItem;
import com.hhp227.yu_minigroup.dto.ProfileVisibility;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.DateUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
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
                Long groupTimestamp = dataSnapshot.child("timestamp").getValue(Long.class);
                Map<String, Boolean> members = new LinkedHashMap<>();
                Map<String, Long> joinTimes = new HashMap<>();

                for (DataSnapshot snapshot : dataSnapshot.child("members").getChildren()) {
                    if (snapshot.getKey() != null) {
                        members.put(snapshot.getKey(), Boolean.TRUE.equals(snapshot.getValue(Boolean.class)));
                    }
                }
                for (DataSnapshot snapshot : dataSnapshot.child("joinTimes").getChildren()) {
                    Long joinTime = snapshot.getValue(Long.class);

                    if (snapshot.getKey() != null && joinTime != null) {
                        joinTimes.put(snapshot.getKey(), joinTime);
                    }
                }
                // 가입 시각을 기록하기 전에 만든 그룹이면 그룹을 만든 사람만 그룹 생성 시각으로 대신한다
                if (authorUid != null && groupTimestamp != null && !joinTimes.containsKey(authorUid)) {
                    joinTimes.put(authorUid, groupTimestamp);
                }
                fetchManagedMembers(members, authorUid, joinTimes, callback);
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
     * Users/{uid}에 등록된 이름. 등록된 이름이 없으면 null을 넘긴다.
     */
    public void getUserName(String uid, Callback callback) {
        callback.onLoading();
        FirebaseDatabase.getInstance().getReference("Users").child(uid).child("name").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                callback.onSuccess(dataSnapshot.getValue(String.class));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    /**
     * 멤버 정보 창에 보여줄 학과, 입학년도, 역할, 가입일. 없거나 읽지 못한 값은 null이다.
     * 전화번호처럼 보여주지 않는 값까지 내려받지 않도록 Users/{uid} 전체 대신 필요한 항목만 읽는다.
     */
    public void getMemberInfo(String groupKey, String uid, Callback callback) {
        DatabaseReference userReference = FirebaseDatabase.getInstance().getReference("Users").child(uid);
        DatabaseReference groupReference = FirebaseDatabase.getInstance().getReference("Groups").child(groupKey);
        Task<DataSnapshot> department = getIfPublic(userReference, "department", ProfileVisibility.DEPARTMENT_PUBLIC);
        Task<DataSnapshot> userNumber = getIfPublic(userReference, "userNumber", ProfileVisibility.USER_NUMBER_PUBLIC);
        Task<DataSnapshot> authorUid = groupReference.child("authorUid").get();
        Task<DataSnapshot> groupTimestamp = groupReference.child("timestamp").get();
        Task<DataSnapshot> joinTime = groupReference.child("joinTimes").child(uid).get();

        callback.onLoading();
        Tasks.whenAllComplete(department, userNumber, authorUid, groupTimestamp, joinTime).addOnSuccessListener(tasks -> {
            boolean isAuthor = uid.equals(getValue(authorUid));
            Object time = getValue(joinTime);

            // 가입 시각을 기록하기 전에 만든 그룹이면 그룹을 만든 사람만 그룹 생성 시각으로 대신한다
            if (time == null && isAuthor) {
                time = getValue(groupTimestamp);
            }
            callback.onSuccess(new MemberItem(
                    uid,
                    null,
                    null,
                    getAdmissionYear(getValue(userNumber)),
                    getValue(department) instanceof String ? ((String) getValue(department)).trim() : null,
                    isAuthor ? "운영자" : null,
                    time instanceof Long && (Long) time > 0 ? DateUtil.getShortDateString((Long) time) : null
            ));
        });
    }

    // 본인이 비공개로 바꾼 값은 읽지 않는다. 공개 여부를 확인하지 못해도 읽지 않는다
    private static Task<DataSnapshot> getIfPublic(DatabaseReference userReference, String name, String visibilityName) {
        return userReference.child(visibilityName).get().continueWithTask(task -> {
            if (Boolean.FALSE.equals(task.getResult().getValue())) {
                return Tasks.forResult(null);
            } else {
                return userReference.child(name).get();
            }
        });
    }

    private static Object getValue(Task<DataSnapshot> task) {
        return task.isSuccessful() && task.getResult() != null ? task.getResult().getValue() : null;
    }

    /**
     * 학번 전체는 보여주지 않고 입학년도만 쓴다 (예: 2021123456 → 21학번).
     * 연도로 시작하는 10자리가 아니면 입학년도를 알 수 없으므로 null을 돌려준다.
     */
    private static String getAdmissionYear(Object userNumber) {
        String number = String.valueOf(userNumber).trim();

        return number.matches("(19|20)\\d{8}") && Integer.parseInt(number.substring(0, 4)) <= Calendar.getInstance().get(Calendar.YEAR)
                ? number.substring(2, 4) + "학번" : null;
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
                put("Groups/" + groupKey + "/joinTimes/" + uid, ServerValue.TIMESTAMP); // 신청 시각을 승인(실제 가입) 시각으로 갱신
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
                put("Groups/" + groupKey + "/joinTimes/" + uid, null);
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
     * 회원관리 화면용 — 이름과 함께 이메일(학과 칸)과 구분(관리자/가입대기/회원)을 채운다.
     * 관리자, 가입대기, 회원 순으로 두고 같은 구분 안에서는 이름순.
     */
    private void fetchManagedMembers(Map<String, Boolean> members, String authorUid, Map<String, Long> joinTimes, Callback callback) {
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
                final Long joinTime = joinTimes.get(uid);
                final String regDate = joinTime != null ? DateUtil.getShortDateTimeString(joinTime) : "-";

                usersReference.child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                        complete(resolveName(dataSnapshot, uid), dataSnapshot.child("email").getValue(String.class));
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        complete(uid, null); // 이름을 못 읽어도 멤버 자체는 보여준다
                    }

                    private void complete(String name, String email) {
                        memberItems[index] = new MemberItem(uid, name, null, null, email, division, regDate);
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
    static String resolveName(DataSnapshot dataSnapshot, String uid) {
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
