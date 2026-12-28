package com.hhp227.yu_minigroup.viewmodel;

import android.graphics.Bitmap;
import android.util.Log;
import android.webkit.CookieManager;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.ProfileRepository;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

public class ProfileViewModel extends ViewModel {
    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final ProfileRepository mProfileRepository = new ProfileRepository();

    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<Boolean> mSuccess = new MutableLiveData<>(false);

    private final MutableLiveData<User> mUser = new MutableLiveData<>(mPreferenceManager.getUser());

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final MutableLiveData<Bitmap> mBitmap = new MutableLiveData<>();

    public LiveData<Boolean> isLoading() {
        return mLoading;
    }

    public LiveData<Boolean> isSuccess() {
        return mSuccess;
    }

    public LiveData<User> getUser() {
        return mUser;
    }

    public LiveData<String> getMessage() {
        return mMessage;
    }

    public void setBitmap(Bitmap bitmap) {
        mBitmap.postValue(bitmap);
    }

    public LiveData<Bitmap> getBitmap() {
        return mBitmap;
    }

    public String getCookie() {
        return mCookieManager.getCookie(EndPoint.LOGIN);
    }

    public void sync() {
        mProfileRepository.syncProfile(getCookie(), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mLoading.postValue(false);
                mSuccess.postValue(true);
                mUser.postValue(mPreferenceManager.getUser());
                mMessage.postValue((String) data);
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
    }

    /**
     * @param isUpdate LMS 시절 미리보기/확정 2단계 호출의 잔재. Storage는 한 번에 끝나므로 사용하지 않는다.
     */
    public void uploadImage(final boolean isUpdate) {
        Bitmap bitmap = mBitmap.getValue();

        if (bitmap != null) {
            mProfileRepository.uploadProfileImage(bitmap, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    mLoading.postValue(false);
                    mSuccess.postValue(true);
                    mUser.postValue((User) data);
                    mMessage.postValue("수정되었습니다.");
                }

                @Override
                public void onFailure(Throwable throwable) {
                    Log.e("ProfileViewModel", "프로필 이미지 업로드 실패", throwable);
                    mLoading.postValue(false);
                    mMessage.postValue(throwable.getMessage());
                }

                @Override
                public void onLoading() {
                    mLoading.postValue(true);
                }
            });
        } else {
            mMessage.postValue("이미지를 선택하세요.");
        }
    }
}
