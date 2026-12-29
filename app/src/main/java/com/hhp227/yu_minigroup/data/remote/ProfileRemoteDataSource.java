package com.hhp227.yu_minigroup.data.remote;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.storage.FirebaseStorage;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.dto.ProfileVisibility;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class ProfileRemoteDataSource {
    private static final String FUNCTIONS_REGION = "asia-northeast3";

    // 서버가 학교에서 정보를 받아 Users/{uid}에 저장하고 저장한 값을 돌려준다
    public void syncSchoolProfile(String password, Callback callback) {
        callback.onLoading();
        FirebaseFunctions.getInstance(FUNCTIONS_REGION)
                .getHttpsCallable("syncSchoolProfile")
                .withTimeout(65, TimeUnit.SECONDS)
                .call(Collections.singletonMap("password", password))
                .addOnSuccessListener(result -> callback.onSuccess(result.getData()))
                .addOnFailureListener(callback::onFailure);
    }

    public void getSchoolProfile(String uid, Callback callback) {
        callback.onLoading();
        FirebaseDatabase.getInstance().getReference("Users").child(uid).get()
                .addOnSuccessListener((DataSnapshot dataSnapshot) -> callback.onSuccess((Map<String, Object>) dataSnapshot.getValue()))
                .addOnFailureListener(callback::onFailure);
    }

    public void updateProfileVisibility(String uid, ProfileVisibility visibility, Callback callback) {
        Map<String, Object> childUpdates = new HashMap<>();

        childUpdates.put(ProfileVisibility.DEPARTMENT_PUBLIC, visibility.isDepartmentPublic());
        childUpdates.put(ProfileVisibility.USER_NUMBER_PUBLIC, visibility.isUserNumberPublic());
        callback.onLoading();
        FirebaseDatabase.getInstance().getReference("Users").child(uid).updateChildren(childUpdates)
                .addOnSuccessListener(unused -> callback.onSuccess(visibility))
                .addOnFailureListener(callback::onFailure);
    }

    // 표시 쪽은 uid로 URL을 조립하므로(EndPoint.USER_IMAGE) 경로를 uid로 고정하고 덮어쓴다
    public void uploadProfileImage(String uid, byte[] image, Callback callback) {
        callback.onLoading();
        FirebaseStorage.getInstance()
                .getReference(EndPoint.STORAGE_PROFILE_IMAGE_PATH)
                .child(uid.concat(".jpg"))
                .putBytes(image)
                .addOnSuccessListener(taskSnapshot -> callback.onSuccess(uid))
                .addOnFailureListener(callback::onFailure);
    }
}
