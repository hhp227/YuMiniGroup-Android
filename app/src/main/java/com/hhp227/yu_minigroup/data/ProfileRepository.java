package com.hhp227.yu_minigroup.data;

import android.graphics.Bitmap;

import com.hhp227.yu_minigroup.data.local.AuthLocalDataSource;
import com.hhp227.yu_minigroup.data.remote.ProfileRemoteDataSource;
import com.hhp227.yu_minigroup.dto.ProfileVisibility;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.ProfileImageCache;

import java.io.ByteArrayOutputStream;
import java.util.Map;

public class ProfileRepository {
    private final ProfileRemoteDataSource mProfileRemoteDataSource = new ProfileRemoteDataSource();

    private final AuthLocalDataSource mAuthLocalDataSource = new AuthLocalDataSource();

    // 학교에서 내 정보를 새로 받아 Firebase에 등록한다
    public void syncSchoolProfile(Callback callback) {
        String password = mAuthLocalDataSource.getSavedPassword();

        if (password != null) {
            mProfileRemoteDataSource.syncSchoolProfile(password, storeProfile(callback));
        } else {
            callback.onFailure(new Exception("저장된 로그인 정보가 없습니다. 다시 로그인해주세요."));
        }
    }

    // Firebase에 등록된 내 정보를 읽는다. 등록한 적이 없으면 기존 사용자 정보를 그대로 돌려준다
    public void getSchoolProfile(Callback callback) {
        User user = mAuthLocalDataSource.getUser();

        if (user != null && user.getUid() != null) {
            mProfileRemoteDataSource.getSchoolProfile(user.getUid(), storeProfile(callback));
        } else {
            callback.onFailure(new Exception("로그인이 필요합니다."));
        }
    }

    public void getProfileVisibility(Callback callback) {
        User user = mAuthLocalDataSource.getUser();

        if (user != null && user.getUid() != null) {
            mProfileRemoteDataSource.getSchoolProfile(user.getUid(), new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    Map<String, Object> profile = (Map<String, Object>) data;

                    callback.onSuccess(new ProfileVisibility(
                            profile == null || !Boolean.FALSE.equals(profile.get(ProfileVisibility.DEPARTMENT_PUBLIC)),
                            profile == null || !Boolean.FALSE.equals(profile.get(ProfileVisibility.USER_NUMBER_PUBLIC))
                    ));
                }

                @Override
                public void onFailure(Throwable throwable) {
                    callback.onFailure(throwable);
                }

                @Override
                public void onLoading() {
                    callback.onLoading();
                }
            });
        } else {
            callback.onFailure(new Exception("로그인이 필요합니다."));
        }
    }

    public void updateProfileVisibility(ProfileVisibility visibility, Callback callback) {
        User user = mAuthLocalDataSource.getUser();

        if (user != null && user.getUid() != null) {
            mProfileRemoteDataSource.updateProfileVisibility(user.getUid(), visibility, callback);
        } else {
            callback.onFailure(new Exception("로그인이 필요합니다."));
        }
    }

    // 성공하면 사진이 바뀐 사용자 정보를 돌려준다
    public void uploadProfileImage(Bitmap bitmap, Callback callback) {
        User user = mAuthLocalDataSource.getUser();

        if (user != null && user.getUid() != null && !user.getUid().isEmpty()) {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();

            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
            mProfileRemoteDataSource.uploadProfileImage(user.getUid(), byteArrayOutputStream.toByteArray(), new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    ProfileImageCache.clear();
                    callback.onSuccess(user);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    callback.onFailure(new Exception("실패했습니다.", throwable));
                }

                @Override
                public void onLoading() {
                    callback.onLoading();
                }
            });
        } else {
            callback.onFailure(new Exception("로그인 정보를 찾을 수 없습니다."));
        }
    }

    private Callback storeProfile(Callback callback) {
        return new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                User user = mAuthLocalDataSource.getUser();
                Map<String, Object> profile = (Map<String, Object>) data;

                if (user == null) {
                    callback.onFailure(new Exception("로그인이 필요합니다."));
                    return;
                }
                if (profile != null) {
                    String name = (String) profile.get("name");

                    if (name != null && !name.isEmpty()) {
                        user.setName(name);
                    }
                    user.setNumber((String) profile.get("userNumber"));
                    user.setDepartment((String) profile.get("department"));
                    user.setGrade((String) profile.get("grade"));
                    user.setPhoneNumber((String) profile.get("phoneNumber"));
                    mAuthLocalDataSource.storeUser(user);
                }
                callback.onSuccess(user);
            }

            @Override
            public void onFailure(Throwable throwable) {
                callback.onFailure(throwable);
            }

            @Override
            public void onLoading() {
                callback.onLoading();
            }
        };
    }
}
