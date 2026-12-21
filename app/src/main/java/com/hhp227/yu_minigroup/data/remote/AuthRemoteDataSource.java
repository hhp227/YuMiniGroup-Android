package com.hhp227.yu_minigroup.data.remote;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.annotation.NonNull;
import com.android.volley.Header;
import com.android.volley.NetworkResponse;
import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.TimeoutError;
import com.android.volley.VolleyError;
import com.android.volley.VolleyLog;
import com.android.volley.toolbox.HttpHeaderParser;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.StringRequest;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageException;
import com.google.firebase.storage.StorageMetadata;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import net.htmlparser.jericho.Element;
import net.htmlparser.jericho.Source;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.LinkedHashMap;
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
     * Users/{uid}를 읽어 User로 돌려준다. 아직 없으면 null을 넘긴다.
     * number는 종합정보시스템에서 받아온 계정에만 있으므로, 이 값으로 처음 로그인인지 판단한다 (AuthRepository.finishLogin).
     */
    public void getUserProfile(String uid, final Callback callback) {
        FirebaseDatabase.getInstance().getReference("Users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    User user = new User();

                    user.setUid(dataSnapshot.child("uid").getValue(String.class));
                    user.setName(dataSnapshot.child("name").getValue(String.class));
                    user.setEmail(dataSnapshot.child("email").getValue(String.class));
                    user.setNumber(dataSnapshot.child("number").getValue(String.class));
                    user.setDepartment(dataSnapshot.child("department").getValue(String.class));
                    user.setGrade(dataSnapshot.child("grade").getValue(String.class));
                    callback.onSuccess(user);
                } else {
                    callback.onSuccess(null);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    /**
     * 멤버 목록이 uid로 이름을 찾을 수 있도록 Users/{uid}를 채운다. iOS와 같은 포맷(uid/email/name)에 number/department/grade를 더한다.
     * setValue가 아닌 병합이라 비어 있는 값은 건드리지 않는다.
     */
    public void saveUserProfile(String uid, User user) {
        Map<String, Object> childUpdates = new HashMap<>();

        childUpdates.put("uid", uid);
        putIfNotEmpty(childUpdates, "email", user.getEmail());
        putIfNotEmpty(childUpdates, "name", user.getName());
        putIfNotEmpty(childUpdates, "number", user.getNumber());
        putIfNotEmpty(childUpdates, "department", user.getDepartment());
        putIfNotEmpty(childUpdates, "grade", user.getGrade());
        FirebaseDatabase.getInstance().getReference("Users").child(uid).updateChildren(childUpdates);
    }

    /**
     * 종합정보시스템에 로그인해 이름·학번·학과·학년·이메일과 증명사진을 가져온다.
     * 응답에 주민번호 일부, 주소, 연락처 같은 정보도 함께 오므로 필요한 필드만 꺼내고, 디스크 캐시에도 남기지 않는다.
     */
    public void fetchYUPortalProfile(final String id, final String password, final Callback callback) {
        final PortalSession session = new PortalSession();
        StringRequest loginRequest = new StringRequest(Request.Method.POST, EndPoint.YU_PORTAL_LOGIN, new Response.Listener<String>() {
            @Override
            public void onResponse(String response) {
                // 성공하면 메인 화면(index.xml)으로, 실패하면 alert 후 로그인 화면(std_login.jsp)으로 보내는 스크립트가 온다
                if (response.contains("/std5/cm/main/index.xml") && !response.contains("std_login.jsp")) {
                    fetchPortalUserInfo(session, id, callback);
                } else {
                    callback.onFailure(new Exception("종합정보시스템 로그인에 실패했습니다."));
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                VolleyLog.e("%s", error.getMessage());
                callback.onFailure(new Exception("종합정보시스템에 연결하지 못했습니다. 잠시 후 다시 시도해주세요."));
            }
        }) {
            @Override
            protected Map<String, String> getParams() {
                Map<String, String> params = new HashMap<>();

                params.put("userno", id);
                params.put("passwd", password);
                params.put("login_gb", "0");
                return params;
            }

            @Override
            protected Response<String> parseNetworkResponse(NetworkResponse response) {
                session.store(response);
                return super.parseNetworkResponse(response);
            }
        };

        loginRequest.setShouldCache(false);
        callback.onLoading();
        AppController.getInstance().addToRequestQueue(loginRequest);
    }

    // 세션 확인 겸 이름(학적 조회가 비어 있을 때의 대비)을 받는다
    private void fetchPortalUserInfo(final PortalSession session, final String id, final Callback callback) {
        requestPortalJson(session, EndPoint.YU_PORTAL_USER_INFO, new JSONObject(), new Response.Listener<JSONObject>() {
            @Override
            public void onResponse(JSONObject result) {
                User user = new User();

                user.setUserId(id);
                String number = optText(result, "stdNo");

                user.setName(optText(result, "userKorNm"));
                user.setNumber(number != null ? number : id);
                fetchPortalStudentInfo(session, user, callback);
            }
        }, callback);
    }

    private void fetchPortalStudentInfo(final PortalSession session, final User user, final Callback callback) {
        requestPortalJson(session, EndPoint.YU_PORTAL_STUDENT_INFO, studentNumberParam(user), new Response.Listener<JSONObject>() {
            @Override
            public void onResponse(JSONObject result) {
                String name = optText(result, "korNm");
                String department = optText(result, "sustNm");
                String major = optText(result, "mjNm");

                if (name != null) {
                    user.setName(name);
                }
                // 학부 아래 전공이 따로 있으면 함께 보여준다 (학과와 전공이 같으면 한 번만)
                user.setDepartment(department == null ? major : major == null || major.equals(department) ? department : department + " " + major);
                user.setGrade(optText(result, "nowShyrNm"));
                fetchPortalContactInfo(session, user, callback);
            }
        }, callback);
    }

    private void fetchPortalContactInfo(final PortalSession session, final User user, final Callback callback) {
        requestPortalJson(session, EndPoint.YU_PORTAL_CONTACT_INFO, studentNumberParam(user), new Response.Listener<JSONObject>() {
            @Override
            public void onResponse(JSONObject result) {
                user.setEmail(optText(result, "email"));
                fetchPortalPhoto(session, user, callback);
            }
        }, callback);
    }

    // 사진은 없어도 가입을 막지 않는다 — 실패하거나 JPEG가 아니면 null로 넘긴다
    private void fetchPortalPhoto(final PortalSession session, final User user, final Callback callback) {
        PortalPhotoRequest photoRequest = new PortalPhotoRequest(session, new Response.Listener<byte[]>() {
            @Override
            public void onResponse(byte[] photo) {
                boolean isJpeg = photo != null && photo.length > 2 && (photo[0] & 0xFF) == 0xFF && (photo[1] & 0xFF) == 0xD8;

                callback.onSuccess(new PortalProfile(user, isJpeg ? photo : null));
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                VolleyLog.e("%s", error.getMessage());
                callback.onSuccess(new PortalProfile(user, null));
            }
        });

        AppController.getInstance().addToRequestQueue(photoRequest);
    }

    /**
     * 증명사진을 프로필 이미지(Storage profile_images/{uid}.jpg)로 올린다.
     * 이미 프로필 사진이 있으면(직접 바꾼 사진일 수 있으므로) 덮어쓰지 않는다. 결과와 관계없이 onComplete를 부른다.
     */
    public void uploadProfileImageIfAbsent(String uid, final byte[] photo, final Runnable onComplete) {
        if (photo == null) {
            onComplete.run();
            return;
        }
        final StorageReference storageReference = FirebaseStorage.getInstance()
                .getReference(EndPoint.STORAGE_PROFILE_IMAGE_PATH)
                .child(uid.concat(".jpg"));

        storageReference.getMetadata()
                .addOnSuccessListener(new OnSuccessListener<StorageMetadata>() {
                    @Override
                    public void onSuccess(StorageMetadata storageMetadata) {
                        onComplete.run();
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        if (e instanceof StorageException && ((StorageException) e).getErrorCode() == StorageException.ERROR_OBJECT_NOT_FOUND) {
                            storageReference.putBytes(photo)
                                    .addOnCompleteListener(new OnCompleteListener<UploadTask.TaskSnapshot>() {
                                        @Override
                                        public void onComplete(@NonNull Task<UploadTask.TaskSnapshot> task) {
                                            if (!task.isSuccessful()) {
                                                Log.e("AuthRemoteDataSource", "프로필 이미지 업로드 실패", task.getException());
                                            }
                                            onComplete.run();
                                        }
                                    });
                        } else {
                            onComplete.run();
                        }
                    }
                });
    }

    private void requestPortalJson(final PortalSession session, String url, JSONObject req, final Response.Listener<JSONObject> listener, final Callback callback) {
        JSONObject body = new JSONObject();

        try {
            body.put("req", req);
        } catch (JSONException e) {
            callback.onFailure(e);
            return;
        }
        JsonObjectRequest jsonObjectRequest = new JsonObjectRequest(Request.Method.POST, url, body, new Response.Listener<JSONObject>() {
            @Override
            public void onResponse(JSONObject response) {
                JSONArray array = response.optJSONArray("result");
                JSONObject result = array != null ? array.optJSONObject(0) : response.optJSONObject("result");

                if (result != null) {
                    listener.onResponse(result);
                } else {
                    callback.onFailure(new Exception("종합정보시스템에서 정보를 가져오지 못했습니다."));
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                // 세션이 없으면 500(LoginSession Timeout)으로 온다
                VolleyLog.e("%s", error.getMessage());
                callback.onFailure(new Exception("종합정보시스템에서 정보를 가져오지 못했습니다. 잠시 후 다시 시도해주세요."));
            }
        }) {
            @Override
            public Map<String, String> getHeaders() {
                return session.headers();
            }
        };

        jsonObjectRequest.setShouldCache(false);
        AppController.getInstance().addToRequestQueue(jsonObjectRequest);
    }

    private static JSONObject studentNumberParam(User user) {
        JSONObject req = new JSONObject();

        try {
            req.put("stdNo", user.getNumber());
        } catch (JSONException e) {
            Log.e("AuthRemoteDataSource", "학번 파라미터 생성 실패", e);
        }
        return req;
    }

    // optString은 JSON null을 "null" 문자열로 돌려주므로, null·빈 값은 없는 값으로 다룬다
    private static String optText(JSONObject object, String key) {
        String value = object.isNull(key) ? null : object.optString(key, "").trim();

        return value == null || value.isEmpty() ? null : value;
    }

    private static void putIfNotEmpty(Map<String, Object> map, String key, String value) {
        if (value != null && !value.isEmpty()) {
            map.put(key, value);
        }
    }

    // 종합정보시스템 조회 결과 — 사진은 없을 수 있다
    public static class PortalProfile {
        public final User user;

        public final byte[] photo;

        PortalProfile(User user, byte[] photo) {
            this.user = user;
            this.photo = photo;
        }
    }

    // Volley는 쿠키를 저장하지 않으므로 로그인 응답의 Set-Cookie(STD5SID, SESSIONID_STD5 등)를 모아 이후 요청에 붙인다
    private static class PortalSession {
        private final Map<String, String> mCookies = new LinkedHashMap<>();

        synchronized void store(NetworkResponse response) {
            if (response.allHeaders != null) {
                for (Header header : response.allHeaders) {
                    if ("Set-Cookie".equalsIgnoreCase(header.getName())) {
                        String pair = header.getValue().split(";", 2)[0];
                        int index = pair.indexOf('=');

                        if (index > 0) {
                            mCookies.put(pair.substring(0, index).trim(), pair.substring(index + 1).trim());
                        }
                    }
                }
            }
        }

        synchronized Map<String, String> headers() {
            Map<String, String> headers = new HashMap<>();
            StringBuilder cookie = new StringBuilder();

            for (Map.Entry<String, String> entry : mCookies.entrySet()) {
                if (cookie.length() > 0) {
                    cookie.append("; ");
                }
                cookie.append(entry.getKey()).append('=').append(entry.getValue());
            }
            headers.put("Cookie", cookie.toString());
            return headers;
        }
    }

    private static class PortalPhotoRequest extends Request<byte[]> {
        private final PortalSession mSession;

        private final Response.Listener<byte[]> mListener;

        PortalPhotoRequest(PortalSession session, Response.Listener<byte[]> listener, Response.ErrorListener errorListener) {
            super(Method.GET, EndPoint.YU_PORTAL_PHOTO, errorListener);
            mSession = session;
            mListener = listener;
            setShouldCache(false);
        }

        @Override
        public Map<String, String> getHeaders() {
            return mSession.headers();
        }

        @Override
        protected Response<byte[]> parseNetworkResponse(NetworkResponse response) {
            return Response.success(response.data, HttpHeaderParser.parseCacheHeaders(response));
        }

        @Override
        protected void deliverResponse(byte[] response) {
            mListener.onResponse(response);
        }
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
