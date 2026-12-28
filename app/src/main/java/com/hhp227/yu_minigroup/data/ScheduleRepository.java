package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.remote.ScheduleRemoteDataSource;
import com.hhp227.yu_minigroup.helper.Callback;

public class ScheduleRepository {
    private final ScheduleRemoteDataSource mScheduleRemoteDataSource = new ScheduleRemoteDataSource();

    public void getAcademicSchedule(int year, int month, Callback callback) {
        mScheduleRemoteDataSource.getAcademicSchedule(year, month, callback);
    }
}
