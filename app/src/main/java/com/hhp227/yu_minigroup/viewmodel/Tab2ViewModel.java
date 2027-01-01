package com.hhp227.yu_minigroup.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.ScheduleRepository;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Tab2ViewModel extends ViewModel {
    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<List<Map<String, String>>> mItemList = new MutableLiveData<>(Collections.emptyList());

    // yyyy-MM-dd, 고른 날짜가 없으면 null
    private final MutableLiveData<String> mSelectedDate = new MutableLiveData<>();

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final MutableLiveData<Calendar> mCalendar = new MutableLiveData<>(Calendar.getInstance());

    private final List<Map<String, String>> mGroupScheduleList = new ArrayList<>();

    private final List<Map<String, String>> mAcademicScheduleList = new ArrayList<>();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final ScheduleRepository mScheduleRepository;

    private final boolean mIsAdmin;

    private final String mKey;

    public Tab2ViewModel(SavedStateHandle savedStateHandle, ScheduleRepository scheduleRepository) {
        mScheduleRepository = scheduleRepository;

        Boolean isAdmin = savedStateHandle.get("admin");

        mIsAdmin = isAdmin != null && isAdmin;
        mKey = savedStateHandle.get("key");
    }

    public LiveData<Calendar> getCalendar() {
        return mCalendar;
    }

    public LiveData<List<Map<String, String>>> getItemList() {
        return mItemList;
    }

    public LiveData<String> getSelectedDate() {
        return mSelectedDate;
    }

    public LiveData<String> getMessage() {
        return mMessage;
    }

    public void previousMonth(Calendar calendar) {
        if (calendar != null) {
            calendar.add(Calendar.MONTH, -1);
            mSelectedDate.setValue(null);
            mCalendar.postValue(calendar);
        }
    }

    public void nextMonth(Calendar calendar) {
        if (calendar != null) {
            calendar.add(Calendar.MONTH, 1);
            mSelectedDate.setValue(null);
            mCalendar.postValue(calendar);
        }
    }

    // 고른 날짜가 포함된 일정을 목록에서 강조한다. 같은 날짜를 다시 누르면 해제된다
    public void selectDate(String date) {
        mSelectedDate.setValue(date.equals(mSelectedDate.getValue()) ? null : date);
    }

    // 새로 등록한 일정이 보이도록 그 일정이 시작하는 달(yyyy-MM-dd)로 옮긴다
    public void selectMonth(String date) {
        Calendar calendar = Calendar.getInstance();

        calendar.clear();
        calendar.set(Integer.parseInt(date.substring(0, 4)), Integer.parseInt(date.substring(5, 7)) - 1, 1);
        mSelectedDate.setValue(null);
        mCalendar.setValue(calendar);
    }

    public void fetchDataTask(Calendar calendar) {
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH) + 1;

        mGroupScheduleList.clear();
        mAcademicScheduleList.clear();
        fetchGroupSchedule(year, month);
        fetchAcademicSchedule(year, month);
    }

    // 그룹 일정은 등록한 사람과 그룹장만 지울 수 있다
    public boolean canRemove(Map<String, String> item) {
        User user = mPreferenceManager.getUser();

        return item.get("key") != null && (mIsAdmin || user != null && user.getUid() != null && user.getUid().equals(item.get("uid")));
    }

    public void removeSchedule(Map<String, String> item) {
        mScheduleRepository.removeGroupSchedule(mKey, item.get("key"), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                if (mGroupScheduleList.remove(item)) {
                    updateItemList();
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                mMessage.postValue("일정을 삭제하지 못했습니다.");
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void fetchGroupSchedule(int year, int month) {
        mScheduleRepository.getGroupSchedule(mKey, year, month, new Callback() {
            @SuppressWarnings("unchecked")
            @Override
            public <T> void onSuccess(T data) {
                // 응답을 기다리는 사이 다른 달로 넘겼다면 버린다
                if (isSelected(year, month)) {
                    mGroupScheduleList.clear();
                    mGroupScheduleList.addAll((List<Map<String, String>>) data);
                    updateItemList();
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                if (isSelected(year, month)) {
                    updateItemList();
                    mMessage.postValue("그룹 일정을 불러오지 못했습니다.");
                }
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void fetchAcademicSchedule(int year, int month) {
        mScheduleRepository.getAcademicSchedule(year, month, new Callback() {
            @SuppressWarnings("unchecked")
            @Override
            public <T> void onSuccess(T data) {
                if (isSelected(year, month)) {
                    mLoading.postValue(false);
                    mAcademicScheduleList.clear();
                    mAcademicScheduleList.addAll((List<Map<String, String>>) data);
                    updateItemList();
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                if (isSelected(year, month)) {
                    mLoading.postValue(false);
                    updateItemList();
                    // 연결 실패는 메시지가 null이다
                    mMessage.postValue(throwable.getMessage() != null ? throwable.getMessage() : "학사일정을 불러오지 못했습니다.");
                }
            }

            @Override
            public void onLoading() {
                mLoading.postValue(true);
            }
        });
    }

    // 달력, 그룹 일정, 학사일정 순으로 보여준다
    private void updateItemList() {
        List<Map<String, String>> list = new ArrayList<>();

        list.add(new HashMap<>()); // 0번은 달력 헤더 자리
        list.addAll(mGroupScheduleList);
        list.addAll(mAcademicScheduleList);
        mItemList.postValue(list);
    }

    private boolean isSelected(int year, int month) {
        Calendar calendar = mCalendar.getValue();

        return calendar != null && calendar.get(Calendar.YEAR) == year && calendar.get(Calendar.MONTH) + 1 == month;
    }
}
