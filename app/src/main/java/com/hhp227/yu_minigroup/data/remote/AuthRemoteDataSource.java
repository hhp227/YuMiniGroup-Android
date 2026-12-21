package com.hhp227.yu_minigroup.data.remote;

import android.os.Handler;
import android.os.Looper;
import androidx.annotation.NonNull;
import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.TimeoutError;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.FirebaseDatabase;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.helper.Callback;
import net.htmlparser.jericho.Element;
import net.htmlparser.jericho.Source;

import java.util.HashMap;
import java.util.Map;

public class AuthRemoteDataSource {
    // YU SSO 앞단에서 요청 일부를 응답 없이 끊어버린다(Connection reset) — 응답 전 단계라 재시도해도 로그인 실패 횟수가 늘지 않는다
    private static final int SSO_MAX_ATTEMPTS = 5;

    private static final long SSO_RETRY_DELAY_MS = 300;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private final FirebaseAuth mFirebaseAuth = FirebaseAuth.getInstance();

    public FirebaseUser getCurrentUser() {
        return mFirebaseAuth.getCurrentUser();
    }

    // YU SSO는 재학생 검증 용도로만 쓴다 — LMS가 폐쇄되어 cReturn_Url을 LMS로 보내지 않고, 세션 쿠키도 저장하지 않는다
    public void loginYUSSO(final String id, final String password, final Callback callback) {
        requestYUSSO(id, password, 1, callback);
    }

    private void requestYUSSO(final String id, final String password, final int attempt, final Callback callback) {
        String tagStringReq = "req_login_YU";
        StringRequest stringRequest = new StringRequest(Request.Method.POST, EndPoint.LOGIN, new Response.Listener<String>() {
            @Override
            public void onResponse(String response) {
                try {
                    Source source = new Source(response);

                    source.fullSequentialParse();
                    // 실패 시 login_guide.jsp로 넘기는 err_form(err_code/err_msg)이 내려온다
                    String errCode = getInputValueByName(source, "err_code");
                    String errMessage = getInputValueByName(source, "err_msg");

                    if (errCode == null || errCode.isEmpty()) {
                        callback.onSuccess(id);
                    } else {
                        callback.onFailure(new Exception(errMessage != null && !errMessage.isEmpty() ? errMessage : "아이디 또는 비밀번호가 올바르지 않습니다."));
                    }
                } catch (Exception e) {
                    callback.onFailure(e);
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                if (error.networkResponse == null && !(error instanceof TimeoutError) && attempt < SSO_MAX_ATTEMPTS) {
                    mHandler.postDelayed(() -> requestYUSSO(id, password, attempt + 1, callback), SSO_RETRY_DELAY_MS);
                } else {
                    callback.onFailure(new Exception("영남대 통합로그인 서버에 연결하지 못했습니다. 잠시 후 다시 시도해주세요.", error));
                }
            }
        }) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();

                headers.put("Referer", EndPoint.LOGIN_REFERER); // 필수
                return headers;
            }

            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();

                params.put("cReturn_Url", EndPoint.URL_YU); // LMS(폐쇄) 대신 살아있는 학교 홈페이지로 리턴
                params.put("type", "lms"); // 필수
                params.put("p", "20112030550005B055003090F570256534A010F47070C4556045E18020750110"); // 필수
                params.put("login_gb", "0"); // 필수
                params.put("userId", id);
                params.put("password", password);
                return params;
            }
        };

        AppController.getInstance().addToRequestQueue(stringRequest, tagStringReq);
    }

    public void signIn(String email, String password, final Callback callback) {
        mFirebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(new OnSuccessListener<AuthResult>() {
                    @Override
                    public void onSuccess(AuthResult authResult) {
                        callback.onSuccess(authResult.getUser());
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        callback.onFailure(e);
                    }
                });
    }

    public void register(String email, String password, final Callback callback) {
        mFirebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(new OnSuccessListener<AuthResult>() {
                    @Override
                    public void onSuccess(AuthResult authResult) {
                        callback.onSuccess(authResult.getUser());
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        callback.onFailure(e);
                    }
                });
    }

    public void updatePassword(String newPassword, final Callback callback) {
        final FirebaseUser firebaseUser = mFirebaseAuth.getCurrentUser();

        if (firebaseUser == null) {
            callback.onFailure(new Exception("로그인 상태가 아닙니다."));
            return;
        }
        firebaseUser.updatePassword(newPassword)
                .addOnSuccessListener(new OnSuccessListener<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        callback.onSuccess(firebaseUser);
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        callback.onFailure(e);
                    }
                });
    }

    public void sendPasswordResetEmail(String email, final Callback callback) {
        mFirebaseAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(new OnSuccessListener<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        callback.onSuccess(null);
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        callback.onFailure(e);
                    }
                });
    }

    public void reload(final Callback callback) {
        final FirebaseUser firebaseUser = mFirebaseAuth.getCurrentUser();

        if (firebaseUser == null) {
            callback.onFailure(new Exception("로그인 상태가 아닙니다."));
            return;
        }
        firebaseUser.reload()
                .addOnSuccessListener(new OnSuccessListener<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        callback.onSuccess(firebaseUser);
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        callback.onFailure(e);
                    }
                });
    }

    public void signOut() {
        mFirebaseAuth.signOut();
    }

    /**
     * 멤버 목록이 uid로 이름을 찾을 수 있도록 Users/{uid}를 채운다.
     * 예전에는 FirebaseUser 객체를 통째로 넣어 name이 없었으므로, iOS와 같은 포맷(uid/email/name)으로 맞춘다.
     * 로그인할 때마다 호출해 기존 계정도 다음 로그인 때 보정되게 한다 (setValue가 아닌 병합이라 다른 필드는 보존).
     */
    public void saveUserToFirebase(String uid, String id, String email) {
        Map<String, Object> childUpdates = new HashMap<>();

        childUpdates.put("uid", uid);
        childUpdates.put("email", email);
        childUpdates.put("name", id);
        FirebaseDatabase.getInstance().getReference("Users").child(uid).updateChildren(childUpdates);
    }

    private static String getInputValueByName(Source source, String name) {
        for (Element element : source.getAllElements("input")) {
            if (name.equals(element.getAttributeValue("name"))) {
                return element.getAttributeValue("value");
            }
        }
        return null;
    }
}
