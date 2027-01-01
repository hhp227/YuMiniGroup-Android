package com.hhp227.yu_minigroup.viewmodel;

import android.webkit.CookieManager;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.AppUpdateRepository;
import com.hhp227.yu_minigroup.data.AuthRepository;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

public class MainViewModel extends ViewModel {
    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final AuthRepository mAuthRepository;

    private final AppUpdateRepository mAppUpdateRepository;

    private final MutableLiveData<User> mUser = new MutableLiveData<>(mPreferenceManager.getUser());

    // 사용자에게 알려야 할 새 버전. 없으면 null이다
    private final MutableLiveData<Integer> mAvailableVersion = new MutableLiveData<>();

    // 로그인과 자동 로그인 모두 메인화면을 거치므로 여기에서 푸시를 받을 기기를 등록한다
    public MainViewModel(AuthRepository authRepository, NotificationRepository notificationRepository, AppUpdateRepository appUpdateRepository) {
        mAuthRepository = authRepository;
        mAppUpdateRepository = appUpdateRepository;

        User user = mUser.getValue();

        if (user != null && user.getUid() != null) {
            notificationRepository.registerToken(user.getUid());
        }
        fetchAvailableVersion();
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

    public LiveData<Integer> getAvailableVersion() {
        return mAvailableVersion;
    }

    public void clearAvailableVersion() {
        mAvailableVersion.setValue(null);
    }

    public void postponeUpdate(int versionCode) {
        mAppUpdateRepository.postpone(versionCode);
        clearAvailableVersion();
    }

    public String getCookie() {
        return mCookieManager.getCookie(EndPoint.LOGIN);
    }

    // 업데이트 안내는 부가 기능이라 확인하지 못해도 알리지 않는다
    private void fetchAvailableVersion() {
        mAppUpdateRepository.getAvailableVersion(new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mAvailableVersion.postValue((Integer) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
            }

            @Override
            public void onLoading() {
            }
        });
    }
}
