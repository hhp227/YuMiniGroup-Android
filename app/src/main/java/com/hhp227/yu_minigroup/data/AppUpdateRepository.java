package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.local.AppUpdateLocalDataSource;
import com.hhp227.yu_minigroup.data.remote.AppUpdateRemoteDataSource;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.concurrent.TimeUnit;

public class AppUpdateRepository {
    private static final long POSTPONE_MILLIS = TimeUnit.DAYS.toMillis(1);

    private final AppUpdateRemoteDataSource mAppUpdateRemoteDataSource = new AppUpdateRemoteDataSource();

    private final AppUpdateLocalDataSource mAppUpdateLocalDataSource = new AppUpdateLocalDataSource();

    /**
     * 알려야 할 새 버전의 versionCode를 넘긴다. 새 버전이 없거나 미룬 지 하루가 지나지 않았으면 null이다.
     */
    public void getAvailableVersion(Callback callback) {
        mAppUpdateRemoteDataSource.getAvailableVersion(new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                Integer versionCode = (Integer) data;

                callback.onSuccess(versionCode != null && !isPostponed(versionCode) ? versionCode : null);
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

    public void postpone(int versionCode) {
        mAppUpdateLocalDataSource.setPostponed(versionCode, System.currentTimeMillis());
    }

    private boolean isPostponed(int versionCode) {
        long elapsedMillis = System.currentTimeMillis() - mAppUpdateLocalDataSource.getPostponedTime();

        // 기기 시계를 되돌리면 경과 시간이 음수가 되므로 그때는 다시 알린다
        return versionCode == mAppUpdateLocalDataSource.getPostponedVersion() && elapsedMillis >= 0 && elapsedMillis < POSTPONE_MILLIS;
    }
}
