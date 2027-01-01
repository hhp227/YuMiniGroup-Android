package com.hhp227.yu_minigroup.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import com.hhp227.yu_minigroup.app.AppController;

public class AppUpdateLocalDataSource {
    private static final String PREF_NAME = "AppUpdate";
    private static final String KEY_POSTPONED_VERSION = "postponed_version";
    private static final String KEY_POSTPONED_TIME = "postponed_time";

    private final SharedPreferences mSharedPreferences = AppController.getInstance().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);

    public void setPostponed(int versionCode, long timeMillis) {
        mSharedPreferences.edit()
                .putInt(KEY_POSTPONED_VERSION, versionCode)
                .putLong(KEY_POSTPONED_TIME, timeMillis)
                .apply();
    }

    public int getPostponedVersion() {
        return mSharedPreferences.getInt(KEY_POSTPONED_VERSION, 0);
    }

    public long getPostponedTime() {
        return mSharedPreferences.getLong(KEY_POSTPONED_TIME, 0);
    }
}
