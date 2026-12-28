package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.remote.ScheduleRemoteDataSource;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

public class ScheduleRepository {
    private final ScheduleRemoteDataSource mScheduleRemoteDataSource = new ScheduleRemoteDataSource();

    public void getAcademicSchedule(int year, int month, Callback callback) {
        mScheduleRemoteDataSource.getAcademicSchedule(year, month, callback);
    }

    public void getGroupSchedule(String groupKey, int year, int month, Callback callback) {
        mScheduleRemoteDataSource.getGroupSchedule(groupKey, year, month, callback);
    }

    public void addGroupSchedule(String groupKey, User user, String content, String startDate, String endDate, Callback callback) {
        mScheduleRemoteDataSource.addGroupSchedule(groupKey, user, content, startDate, endDate, callback);
    }

    public void removeGroupSchedule(String groupKey, String scheduleKey, Callback callback) {
        mScheduleRemoteDataSource.removeGroupSchedule(groupKey, scheduleKey, callback);
    }
}
