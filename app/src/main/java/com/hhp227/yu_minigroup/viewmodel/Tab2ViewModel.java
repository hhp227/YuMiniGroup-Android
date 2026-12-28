package com.hhp227.yu_minigroup.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.data.ScheduleRepository;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Tab2ViewModel extends ViewModel {
    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<List<Map<String, String>>> mItemList = new MutableLiveData<>(Collections.emptyList());

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final MutableLiveData<Calendar> mCalendar = new MutableLiveData<>(Calendar.getInstance());

    private final ScheduleRepository mScheduleRepository = new ScheduleRepository();

    public LiveData<Calendar> getCalendar() {
        return mCalendar;
    }

    public LiveData<List<Map<String, String>>> getItemList() {
        return mItemList;
    }

    public LiveData<String> getMessage() {
        return mMessage;
    }

    public void previousMonth(Calendar calendar) {
        if (calendar != null) {
            if (calendar.get(Calendar.MONTH) == calendar.getActualMinimum(Calendar.MONTH)) {
                calendar.set((calendar.get(Calendar.YEAR) - 1), calendar.getActualMaximum(Calendar.MONTH),1);
            } else {
                calendar.set(Calendar.MONTH, calendar.get(Calendar.MONTH) - 1);
            }
            mCalendar.postValue(calendar);
        }
    }

    public void nextMonth(Calendar calendar) {
        if (calendar != null) {
            if (calendar.get(Calendar.MONTH) == calendar.getActualMaximum(Calendar.MONTH)) {
                calendar.set((calendar.get(Calendar.YEAR) + 1), calendar.getActualMinimum(Calendar.MONTH),1);
            } else {
                calendar.set(Calendar.MONTH, calendar.get(Calendar.MONTH) + 1);
            }
            mCalendar.postValue(calendar);
        }
    }

    public void fetchDataTask(Calendar calendar) {
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH) + 1;

        mScheduleRepository.getAcademicSchedule(year, month, new Callback() {
            @SuppressWarnings("unchecked")
            @Override
            public <T> void onSuccess(T data) {
                // 응답을 기다리는 사이 다른 달로 넘겼다면 버린다
                if (isSelected(year, month)) {
                    List<Map<String, String>> list = new ArrayList<>();

                    list.add(new HashMap<>()); // 0번은 달력 헤더 자리
                    list.addAll((List<Map<String, String>>) data);
                    mLoading.postValue(false);
                    mItemList.postValue(list);
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                if (isSelected(year, month)) {
                    mLoading.postValue(false);
                    mItemList.postValue(Collections.singletonList(new HashMap<>()));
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

    private boolean isSelected(int year, int month) {
        Calendar calendar = mCalendar.getValue();

        return calendar != null && calendar.get(Calendar.YEAR) == year && calendar.get(Calendar.MONTH) + 1 == month;
    }
}
