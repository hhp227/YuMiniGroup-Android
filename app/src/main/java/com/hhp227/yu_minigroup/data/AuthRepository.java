package com.hhp227.yu_minigroup.data;

import android.util.Log;
import android.webkit.CookieManager;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.local.AuthLocalDataSource;
import com.hhp227.yu_minigroup.data.remote.AuthRemoteDataSource;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

public class AuthRepository {
    private static final String EMAIL_DOMAIN = "@yu.ac.kr";

    // 심사/테스트용 계정 — SSO를 거치지 않고 Firebase에 바로 가입
    private static final String TEST_USER_ID = "22000000";

    private static final String TEST_USER_PASSWORD = "TestUser";

    // 예전 finishLogin이 학번 자리에 넣던 고정값 — 이 값이 남은 기기는 사용자 정보를 다시 받아온다
    private static final String LEGACY_PLACEHOLDER_NUMBER = "2022000000";

    private final AuthRemoteDataSource mAuthRemoteDataSource;

    private final AuthLocalDataSource mAuthLocalDataSource;

    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    public AuthRepository() {
        this.mAuthRemoteDataSource = new AuthRemoteDataSource();
        this.mAuthLocalDataSource = new AuthLocalDataSource();
    }

    /**
     * Firebase 우선 로그인.
     * 1) Firebase signIn 성공 → 끝 (SSO 안 탐 — 평상시 경로)
     * 2) 실패 → YU SSO로 재학생 인증 → Firebase 가입 (최초 로그인)
     * 3) 가입 충돌(EMAIL_ALREADY_IN_USE) = YU 비밀번호 변경 → 이전 비밀번호로 로그인 후 updatePassword
     * 4) 이전 비밀번호가 없거나 실패 → 재설정 메일 발송
     */
    public void login(final String id, final String password, final Callback callback) {
        callback.onLoading();
        mAuthLocalDataSource.migrateLegacyPassword();
        mAuthRemoteDataSource.signIn(id + EMAIL_DOMAIN, password, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                finishLogin((FirebaseUser) data, id, password, callback);
            }

            @Override
            public void onFailure(Throwable throwable) {
                if (id.equals(TEST_USER_ID) && password.equals(TEST_USER_PASSWORD)) {
                    register(id, password, callback);
                } else {
                    verifyWithYUSSO(id, password, callback);
                }
            }

            @Override
            public void onLoading() {
            }
        });
    }

    /**
     * 자동 로그인 — SSO 없이 Firebase 세션만 확인.
     * 세션이 없으면 저장된 자격증명으로 조용히 재로그인 (레거시 업그레이드/세션 유실 복구).
     * reload의 네트워크 오류는 통과시켜 오프라인 시작을 허용한다.
     */
    public void loginSilently(final Callback callback) {
        callback.onLoading();
        mAuthLocalDataSource.migrateLegacyPassword();
        final FirebaseUser firebaseUser = mAuthRemoteDataSource.getCurrentUser();

        if (firebaseUser != null) {
            mAuthRemoteDataSource.reload(new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    User user = mAuthLocalDataSource.getUser();
                    String savedId = mAuthLocalDataSource.getSavedId();
                    String savedPassword = mAuthLocalDataSource.getSavedPassword();

                    if (user != null && LEGACY_PLACEHOLDER_NUMBER.equals(user.getNumber()) && savedId != null && savedPassword != null) {
                        // 예전 버전이 자리표시 정보(이름=학번)로 저장한 기기 — 한 번만 Users/종합정보시스템에서 다시 채운다
                        finishLogin(firebaseUser, savedId, savedPassword, callback);
                    } else if (user != null) {
                        mCookieManager.setCookie(EndPoint.LOGIN, firebaseUser.getUid());
                        callback.onSuccess(user);
                    } else {
                        callback.onFailure(new Exception("로그인이 필요합니다."));
                    }
                }

                @Override
                public void onFailure(Throwable throwable) {
                    if (throwable instanceof FirebaseAuthInvalidUserException) {
                        // 계정 삭제/비활성 — 세션 무효
                        callback.onFailure(new Exception("세션이 만료되었습니다. 다시 로그인해주세요."));
                    } else {
                        // 네트워크 오류 — 오프라인 시작 허용
                        User user = mAuthLocalDataSource.getUser();

                        if (user != null) {
                            mCookieManager.setCookie(EndPoint.LOGIN, firebaseUser.getUid());
                            callback.onSuccess(user);
                        } else {
                            callback.onFailure(new Exception("로그인이 필요합니다."));
                        }
                    }
                }

                @Override
                public void onLoading() {
                }
            });
        } else {
            String savedId = mAuthLocalDataSource.getSavedId();
            String savedPassword = mAuthLocalDataSource.getSavedPassword();

            if (savedId != null && savedPassword != null && mAuthLocalDataSource.getUser() != null) {
                login(savedId, savedPassword, callback);
            } else {
                callback.onFailure(new Exception("로그인이 필요합니다."));
            }
        }
    }

    public void logout() {
        mAuthRemoteDataSource.signOut();
        mAuthLocalDataSource.clearUser();
        mCookieManager.removeAllCookies(value -> {});
    }

    private void verifyWithYUSSO(final String id, final String password, final Callback callback) {
        mAuthRemoteDataSource.loginYUSSO(id, password, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                register((String) data, password, callback);
            }

            @Override
            public void onFailure(Throwable throwable) {
                callback.onFailure(throwable);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void register(final String id, final String password, final Callback callback) {
        mAuthRemoteDataSource.register(id + EMAIL_DOMAIN, password, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                finishLogin((FirebaseUser) data, id, password, callback);
            }

            @Override
            public void onFailure(Throwable throwable) {
                if (throwable instanceof FirebaseAuthUserCollisionException) {
                    syncChangedPassword(id, password, callback);
                } else {
                    callback.onFailure(throwable);
                }
            }

            @Override
            public void onLoading() {
            }
        });
    }

    // YU 인증은 통과했는데 가입이 충돌 → YU 비밀번호가 바뀐 계정
    private void syncChangedPassword(final String id, final String newPassword, final Callback callback) {
        String savedId = mAuthLocalDataSource.getSavedId();
        String savedPassword = mAuthLocalDataSource.getSavedPassword();

        if (savedId != null && savedId.equalsIgnoreCase(id) && savedPassword != null && savedPassword.equals(newPassword)) {
            // 비밀번호가 그대로인데 가입이 충돌 → 실제 변경이 아니라 Firebase 일시 장애(스로틀 등)
            callback.onFailure(new Exception("일시적인 오류로 로그인하지 못했습니다. 잠시 후 다시 시도해주세요."));
        } else if (savedId != null && savedId.equalsIgnoreCase(id) && savedPassword != null && !savedPassword.equals(newPassword)) {
            mAuthRemoteDataSource.signIn(id + EMAIL_DOMAIN, savedPassword, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    updatePassword(id, newPassword, callback);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    sendResetEmail(id, callback);
                }

                @Override
                public void onLoading() {
                }
            });
        } else {
            sendResetEmail(id, callback);
        }
    }

    private void updatePassword(final String id, final String newPassword, final Callback callback) {
        mAuthRemoteDataSource.updatePassword(newPassword, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                finishLogin((FirebaseUser) data, id, newPassword, callback);
            }

            @Override
            public void onFailure(Throwable throwable) {
                // 이전 비밀번호 signIn은 성공해 세션이 살아있는 상태 — 안내와 상태가 모순되지 않도록 정리
                mAuthRemoteDataSource.signOut();
                sendResetEmail(id, callback);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void sendResetEmail(final String id, final Callback callback) {
        final String email = id + EMAIL_DOMAIN;

        mAuthRemoteDataSource.sendPasswordResetEmail(email, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                callback.onFailure(new Exception("영남대 비밀번호가 변경되어 " + email + "(영남대 웹메일)로 재설정 메일을 보냈습니다. 메일의 링크에서 새 비밀번호로 재설정한 뒤 다시 로그인해주세요."));
            }

            @Override
            public void onFailure(Throwable throwable) {
                callback.onFailure(new Exception("재설정 메일 발송에 실패했습니다. 잠시 후 다시 시도해주세요."));
            }

            @Override
            public void onLoading() {
            }
        });
    }

    /**
     * 로그인 마무리. Users/{uid}에 종합정보시스템에서 받은 정보(number)가 있으면 그대로 쓰고,
     * 없으면(처음 가입했거나 예전에 가입한 계정) 한 번만 받아와 저장하고 증명사진을 프로필 이미지로 올린다.
     * 예전처럼 로그인할 때마다 이름을 학번으로 덮어쓰지 않는다.
     */
    private void finishLogin(final FirebaseUser firebaseUser, final String id, final String password, final Callback callback) {
        mAuthRemoteDataSource.getUserProfile(firebaseUser.getUid(), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                User savedProfile = (User) data;

                if (savedProfile != null && savedProfile.getNumber() != null) {
                    completeLogin(firebaseUser, id, password, savedProfile, callback);
                } else if (id.equals(TEST_USER_ID)) {
                    saveBasicProfileIfMissing(firebaseUser, id, savedProfile);
                    completeLogin(firebaseUser, id, password, savedProfile, callback);
                } else {
                    fetchPortalProfile(firebaseUser, id, password, savedProfile, callback);
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                // Users를 못 읽으면(일시 장애) 저장된 정보를 건드리지 않고 기본값으로 들어간다
                completeLogin(firebaseUser, id, password, null, callback);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void fetchPortalProfile(final FirebaseUser firebaseUser, final String id, final String password, final User savedProfile, final Callback callback) {
        mAuthRemoteDataSource.fetchYUPortalProfile(id, password, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                final AuthRemoteDataSource.PortalProfile portalProfile = (AuthRemoteDataSource.PortalProfile) data;

                savePortalProfile(firebaseUser, id, portalProfile, new Runnable() {
                    @Override
                    public void run() {
                        completeLogin(firebaseUser, id, password, portalProfile.user, callback);
                    }
                });
            }

            @Override
            public void onFailure(Throwable throwable) {
                // 종합정보시스템 장애가 로그인을 막지 않도록 기본값으로 들어가고, number가 비어 있으니 다음 로그인 때 다시 받아온다
                Log.e("AuthRepository", "종합정보시스템 정보 가져오기 실패", throwable);
                saveBasicProfileIfMissing(firebaseUser, id, savedProfile);
                completeLogin(firebaseUser, id, password, savedProfile, callback);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    /**
     * 프로필 동기화 — 종합정보시스템에서 이름·학과·학년·이메일을 다시 받아와 Users/{uid}와 기기의 사용자 정보를 갱신한다.
     * 로그인 때와 달리 실패를 그대로 알린다. 프로필 사진은 직접 바꾼 사진일 수 있어 없을 때만 증명사진으로 채운다.
     */
    public void syncProfile(final Callback callback) {
        final FirebaseUser firebaseUser = mAuthRemoteDataSource.getCurrentUser();
        final String savedId = mAuthLocalDataSource.getSavedId();
        final String savedPassword = mAuthLocalDataSource.getSavedPassword();

        if (firebaseUser == null || savedId == null || savedPassword == null) {
            callback.onFailure(new Exception("로그인 정보가 없습니다. 다시 로그인해주세요."));
        } else if (savedId.equals(TEST_USER_ID)) {
            callback.onFailure(new Exception("테스트 계정은 종합정보시스템과 동기화할 수 없습니다."));
        } else {
            mAuthRemoteDataSource.fetchYUPortalProfile(savedId, savedPassword, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    final AuthRemoteDataSource.PortalProfile portalProfile = (AuthRemoteDataSource.PortalProfile) data;

                    savePortalProfile(firebaseUser, savedId, portalProfile, new Runnable() {
                        @Override
                        public void run() {
                            completeLogin(firebaseUser, savedId, savedPassword, portalProfile.user, callback);
                        }
                    });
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
        }
    }

    // 받아온 정보를 Users/{uid}에 저장하고, 프로필 사진이 없으면 증명사진을 올린 뒤 onComplete를 부른다
    private void savePortalProfile(FirebaseUser firebaseUser, String id, AuthRemoteDataSource.PortalProfile portalProfile, Runnable onComplete) {
        if (portalProfile.user.getEmail() == null) {
            portalProfile.user.setEmail(id + EMAIL_DOMAIN);
        }
        mAuthRemoteDataSource.saveUserProfile(firebaseUser.getUid(), portalProfile.user);
        mAuthRemoteDataSource.uploadProfileImageIfAbsent(firebaseUser.getUid(), portalProfile.photo, onComplete);
    }

    // 멤버 목록이 uid로 이름을 찾을 수 있도록, 이름이 없을 때만 학번과 학교 메일로 채운다
    private void saveBasicProfileIfMissing(FirebaseUser firebaseUser, String id, User savedProfile) {
        if (savedProfile == null || savedProfile.getName() == null) {
            User basicProfile = new User();

            basicProfile.setName(id);
            basicProfile.setEmail(id + EMAIL_DOMAIN);
            mAuthRemoteDataSource.saveUserProfile(firebaseUser.getUid(), basicProfile);
        }
    }

    private void completeLogin(FirebaseUser firebaseUser, String id, String password, User profile, Callback callback) {
        User user = new User();

        user.setUid(firebaseUser.getUid());
        user.setUserId(id);
        user.setPassword("");
        user.setName(profile != null && profile.getName() != null ? profile.getName() : id);
        user.setNumber(profile != null && profile.getNumber() != null ? profile.getNumber() : id);
        user.setDepartment(profile != null ? profile.getDepartment() : null);
        user.setGrade(profile != null ? profile.getGrade() : null);
        user.setPhoneNumber("010-0000-0000");
        user.setEmail(profile != null && profile.getEmail() != null ? profile.getEmail() : id + EMAIL_DOMAIN);
        mAuthLocalDataSource.putCredentials(id, password);
        mAuthLocalDataSource.storeUser(user);
        mCookieManager.setCookie(EndPoint.LOGIN, firebaseUser.getUid());
        callback.onSuccess(user);
    }
}
