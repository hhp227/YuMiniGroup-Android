package com.hhp227.yu_minigroup.data;

import android.graphics.Bitmap;

import com.hhp227.yu_minigroup.data.local.AuthLocalDataSource;
import com.hhp227.yu_minigroup.data.remote.ProfileRemoteDataSource;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.io.ByteArrayOutputStream;

public class ProfileRepository {
    private final ProfileRemoteDataSource mProfileRemoteDataSource = new ProfileRemoteDataSource();

    private final AuthLocalDataSource mAuthLocalDataSource = new AuthLocalDataSource();

    public void syncProfile(String cookie, Callback callback) {
        mProfileRemoteDataSource.syncProfile(cookie, callback);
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
}
