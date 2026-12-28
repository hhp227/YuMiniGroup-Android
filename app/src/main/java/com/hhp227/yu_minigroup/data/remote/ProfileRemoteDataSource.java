package com.hhp227.yu_minigroup.data.remote;

import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.google.firebase.storage.FirebaseStorage;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.helper.Callback;

import org.json.JSONException;

import java.util.HashMap;
import java.util.Map;

public class ProfileRemoteDataSource {
    // 성공하면 서버가 보낸 안내 문구를 돌려준다
    public void syncProfile(String cookie, Callback callback) {
        callback.onLoading();
        AppController.getInstance().addToRequestQueue(new JsonObjectRequest(Request.Method.POST, EndPoint.SYNC_PROFILE, null, response -> {
            try {
                if (!response.getBoolean("isError")) {
                    callback.onSuccess(response.getString("message"));
                } else {
                    callback.onFailure(new Exception("동기화 실패"));
                }
            } catch (JSONException e) {
                callback.onFailure(e);
            }
        }, callback::onFailure) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();

                headers.put("Cookie", cookie);
                return headers;
            }
        });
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
