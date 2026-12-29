package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.remote.UserRemoteDataSource;
import com.hhp227.yu_minigroup.helper.Callback;

public class UserRepository {
    private final UserRemoteDataSource mUserRemoteDataSource;

    public UserRepository() {
        this.mUserRemoteDataSource = new UserRemoteDataSource();
    }

    public UserRepository(String mGroupKey) {
        this.mUserRemoteDataSource = new UserRemoteDataSource(mGroupKey);
    }

    public boolean isStopRequestMore() {
        return mUserRemoteDataSource.isStopRequestMore();
    }

    public void setLastKey(String lastKey) {
        mUserRemoteDataSource.setLastKey(lastKey);
    }

    public void getManagedMemberList(String groupKey, Callback callback) {
        mUserRemoteDataSource.getManagedMemberList(groupKey, callback);
    }

    public void approveMember(String groupKey, String uid, Callback callback) {
        mUserRemoteDataSource.approveMember(groupKey, uid, callback);
    }

    public void rejectMember(String groupKey, String uid, Callback callback) {
        mUserRemoteDataSource.rejectMember(groupKey, uid, callback);
    }

    public void getUserName(String uid, Callback callback) {
        mUserRemoteDataSource.getUserName(uid, callback);
    }

    public void getMemberInfo(String groupKey, String uid, Callback callback) {
        mUserRemoteDataSource.getMemberInfo(groupKey, uid, callback);
    }

    public void getUserList(int limit, Callback callback) {
        mUserRemoteDataSource.getUserList(limit, callback);
    }
}
