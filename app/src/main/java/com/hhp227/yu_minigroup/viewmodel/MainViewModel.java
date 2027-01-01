package com.hhp227.yu_minigroup.viewmodel;

import android.webkit.CookieManager;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.AuthRepository;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

public class MainViewModel extends ViewModel {
    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final AuthRepository mAuthRepository;

    private final MutableLiveData<User> mUser = new MutableLiveData<>(mPreferenceManager.getUser());

    // 로그인과 자동 로그인 모두 메인화면을 거치므로 여기에서 푸시를 받을 기기를 등록한다
    public MainViewModel(AuthRepository authRepository, NotificationRepository notificationRepository) {
        mAuthRepository = authRepository;

        User user = mUser.getValue();

        if (user != null && user.getUid() != null) {
            notificationRepository.registerToken(user.getUid());
        }
    }

    public void logout() {
        mAuthRepository.logout();
    }

    public void setUser(User user) {
        mUser.postValue(user);
    }

    public LiveData<User> getUser() {
        return mUser;
    }

    public String getCookie() {
        return mCookieManager.getCookie(EndPoint.LOGIN);
    }
}
