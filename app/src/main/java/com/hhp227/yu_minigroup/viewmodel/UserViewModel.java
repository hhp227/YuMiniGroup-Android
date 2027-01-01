package com.hhp227.yu_minigroup.viewmodel;

import android.util.Log;
import android.webkit.CookieManager;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.UserRepository;
import com.hhp227.yu_minigroup.dto.MemberItem;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

public class UserViewModel extends ViewModel {
    public final String mUid, mName, mValue;

    private static final String TAG = UserViewModel.class.getSimpleName();

    private final MutableLiveData<MemberItem> mMemberInfo = new MutableLiveData<>();

    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final UserRepository mUserRepository;

    public UserViewModel(SavedStateHandle savedStateHandle, UserRepository userRepository) {
        mUserRepository = userRepository;
        mUid = savedStateHandle.get("uid");
        mName = savedStateHandle.get("name");
        mValue = savedStateHandle.get("value");

        fetchMemberInfo(savedStateHandle.get("key"));
    }

    public boolean isAuth() {
        return mPreferenceManager.getUser().getUid().equals(mUid);
    }

    public String getCookie() {
        return mCookieManager.getCookie(EndPoint.LOGIN);
    }

    public LiveData<MemberItem> getMemberInfo() {
        return mMemberInfo;
    }

    // 이름과 사진은 목록에서 받은 값으로 먼저 보여주고 나머지는 읽는 대로 채운다
    private void fetchMemberInfo(String groupKey) {
        if (groupKey != null && mUid != null) {
            mUserRepository.getMemberInfo(groupKey, mUid, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    mMemberInfo.setValue((MemberItem) data);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    Log.e(TAG, "멤버 정보 불러오기 실패", throwable);
                }

                @Override
                public void onLoading() {
                }
            });
        }
    }
}
