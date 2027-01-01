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
import com.hhp227.yu_minigroup.dto.ProfileVisibility;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

public class ProfileViewModel extends ViewModel {
    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final ProfileRepository mProfileRepository;

    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<Boolean> mSuccess = new MutableLiveData<>(false);

    private final MutableLiveData<User> mUser = new MutableLiveData<>(mPreferenceManager.getUser());

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final MutableLiveData<Bitmap> mBitmap = new MutableLiveData<>();

    // 아직 읽지 못했으면 null이고, 이때는 설정을 바꿀 수 없다
    private final MutableLiveData<ProfileVisibility> mVisibility = new MutableLiveData<>();

    public ProfileViewModel(ProfileRepository profileRepository) {
        mProfileRepository = profileRepository;

        fetchVisibility();
    }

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

    public LiveData<ProfileVisibility> getVisibility() {
        return mVisibility;
    }

    // 읽은 값을 스위치에 반영할 때도 불리므로 실제로 바뀐 경우에만 저장한다
    public void setDepartmentPublic(boolean isPublic) {
        ProfileVisibility visibility = mVisibility.getValue();

        if (visibility != null && visibility.isDepartmentPublic() != isPublic) {
            updateVisibility(new ProfileVisibility(isPublic, visibility.isUserNumberPublic()));
        }
    }

    public void setUserNumberPublic(boolean isPublic) {
        ProfileVisibility visibility = mVisibility.getValue();

        if (visibility != null && visibility.isUserNumberPublic() != isPublic) {
            updateVisibility(new ProfileVisibility(visibility.isDepartmentPublic(), isPublic));
        }
    }

    public String getCookie() {
        return mCookieManager.getCookie(EndPoint.LOGIN);
    }

    public void sync() {
        mProfileRepository.syncSchoolProfile(new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mLoading.postValue(false);
                mSuccess.postValue(true);
                mUser.postValue((User) data);
                mMessage.postValue("학교 정보를 동기화했습니다.");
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

    private void fetchVisibility() {
        mProfileRepository.getProfileVisibility(new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mVisibility.setValue((ProfileVisibility) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                Log.e("ProfileViewModel", "공개 설정 불러오기 실패", throwable);
                mVisibility.setValue(null);
                mMessage.setValue("공개 설정을 불러오지 못했습니다.");
            }

            @Override
            public void onLoading() {
            }
        });
    }

    // 먼저 화면에 반영하고, 저장하지 못하면 저장되어 있는 값을 다시 읽어 되돌린다
    private void updateVisibility(ProfileVisibility visibility) {
        mVisibility.setValue(visibility);
        mProfileRepository.updateProfileVisibility(visibility, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
            }

            @Override
            public void onFailure(Throwable throwable) {
                Log.e("ProfileViewModel", "공개 설정 저장 실패", throwable);
                mMessage.setValue("공개 설정을 저장하지 못했습니다.");
                fetchVisibility();
            }

            @Override
            public void onLoading() {
            }
        });
    }
}
