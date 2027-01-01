package com.hhp227.yu_minigroup.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import com.hhp227.yu_minigroup.data.UserRepository;
import com.hhp227.yu_minigroup.dto.MemberItem;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.Collections;
import java.util.List;

public class MemberManagementViewModel extends ViewModel {
    private static final String GROUP_KEY = "key";

    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<List<MemberItem>> mItemList = new MutableLiveData<>(Collections.emptyList());

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final UserRepository mUserRepository;

    private final String mGroupKey;

    public MemberManagementViewModel(SavedStateHandle savedStateHandle, UserRepository userRepository) {
        mUserRepository = userRepository;
        mGroupKey = savedStateHandle.get(GROUP_KEY);

        fetchMemberList();
    }

    public LiveData<Boolean> isLoading() {
        return mLoading;
    }

    public LiveData<List<MemberItem>> getItemList() {
        return mItemList;
    }

    public LiveData<String> getMessage() {
        return mMessage;
    }

    public void refresh() {
        fetchMemberList();
    }

    public void approve(MemberItem memberItem) {
        mUserRepository.approveMember(mGroupKey, memberItem.uid, new JoinRequestCallback(memberItem.name + "님의 가입을 승인했습니다."));
    }

    public void reject(MemberItem memberItem) {
        mUserRepository.rejectMember(mGroupKey, memberItem.uid, new JoinRequestCallback(memberItem.name + "님의 가입 신청을 거절했습니다."));
    }

    private void fetchMemberList() {
        if (mGroupKey != null) {
            mUserRepository.getManagedMemberList(mGroupKey, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    mLoading.postValue(false);
                    mItemList.postValue((List<MemberItem>) data);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    mLoading.postValue(false);
                    mMessage.postValue(throwable.getMessage());
                }

                @Override
                public void onLoading() {
                    mLoading.postValue(true);
                }
            });
        } else {
            mMessage.postValue("그룹 정보가 없습니다.");
        }
    }

    // 승인/거절 결과를 알리고, 성공하든 실패하든 목록을 다시 불러와 실제 상태를 보여준다.
    private class JoinRequestCallback implements Callback {
        private final String mSuccessMessage;

        JoinRequestCallback(String successMessage) {
            mSuccessMessage = successMessage;
        }

        @Override
        public <T> void onSuccess(T data) {
            mMessage.postValue(mSuccessMessage);
            fetchMemberList();
        }

        @Override
        public void onFailure(Throwable throwable) {
            mMessage.postValue(throwable.getMessage());
            fetchMemberList();
        }

        @Override
        public void onLoading() {
            mLoading.postValue(true);
        }
    }
}
