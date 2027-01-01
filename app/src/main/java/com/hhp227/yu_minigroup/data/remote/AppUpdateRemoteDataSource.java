package com.hhp227.yu_minigroup.data.remote;

import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.install.model.UpdateAvailability;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.helper.Callback;

public class AppUpdateRemoteDataSource {
    private final AppUpdateManager mAppUpdateManager = AppUpdateManagerFactory.create(AppController.getInstance());

    /**
     * Play 스토어에 이 기기에서 받을 수 있는 새 버전이 있으면 그 versionCode를, 없으면 null을 넘긴다.
     * Play 스토어로 설치하지 않은 앱(개발 중 설치 등)은 확인할 수 없어 실패한다.
     */
    public void getAvailableVersion(Callback callback) {
        callback.onLoading();
        mAppUpdateManager.getAppUpdateInfo()
                .addOnSuccessListener(appUpdateInfo -> callback.onSuccess(
                        appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ? appUpdateInfo.availableVersionCode() : null
                ))
                .addOnFailureListener(callback::onFailure);
    }
}
