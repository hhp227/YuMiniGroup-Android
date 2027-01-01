package com.hhp227.yu_minigroup.viewmodel;

import android.text.TextUtils;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.ScheduleRepository;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.Calendar;
import java.util.Locale;

public class CreateScheduleViewModel extends ViewModel {
    public final MutableLiveData<String> content;

    private static final String CONTENT = "content", START_DATE = "startDate", END_DATE = "endDate";

    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final MutableLiveData<String> mResult = new MutableLiveData<>();

    private final MutableLiveData<String> mStartDate, mEndDate; // yyyy-MM-dd

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final ScheduleRepository mScheduleRepository;

    private final String mGroupKey;

    public CreateScheduleViewModel(SavedStateHandle savedStateHandle, ScheduleRepository scheduleRepository) {
        mScheduleRepository = scheduleRepository;

        String today = getDate(Calendar.getInstance());

        mGroupKey = savedStateHandle.get("grp_key");
        content = savedStateHandle.getLiveData(CONTENT, "");
        mStartDate = savedStateHandle.getLiveData(START_DATE, today);
        mEndDate = savedStateHandle.getLiveData(END_DATE, today);
    }

    public LiveData<Boolean> getLoading() {
        return mLoading;
    }

    public LiveData<String> getMessage() {
        return mMessage;
    }

    // 등록에 성공하면 시작일이 들어온다
    public LiveData<String> getResult() {
        return mResult;
    }

    public LiveData<String> getStartDate() {
        return mStartDate;
    }

    public LiveData<String> getEndDate() {
        return mEndDate;
    }

    public void setStartDate(Calendar calendar) {
        String startDate = getDate(calendar);
        String endDate = mEndDate.getValue();

        mStartDate.setValue(startDate);
        // 시작일을 종료일 뒤로 옮기면 종료일도 따라간다
        if (endDate == null || endDate.compareTo(startDate) < 0) {
            mEndDate.setValue(startDate);
        }
    }

    public void setEndDate(Calendar calendar) {
        mEndDate.setValue(getDate(calendar));
    }

    public void actionSend() {
        String text = content.getValue() != null ? content.getValue().trim() : "";
        String startDate = mStartDate.getValue();
        String endDate = mEndDate.getValue();

        if (TextUtils.isEmpty(text)) {
            mMessage.setValue("일정 내용을 입력하세요.");
        } else if (startDate == null || endDate == null || endDate.compareTo(startDate) < 0) {
            mMessage.setValue("종료일이 시작일보다 빠릅니다.");
        } else if (!Boolean.TRUE.equals(mLoading.getValue())) {
            mScheduleRepository.addGroupSchedule(mGroupKey, mPreferenceManager.getUser(), text, startDate, endDate, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    mLoading.setValue(false);
                    mResult.setValue((String) data);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    mLoading.setValue(false);
                    mMessage.setValue("일정을 등록하지 못했습니다.");
                }

                @Override
                public void onLoading() {
                    mLoading.setValue(true);
                }
            });
        }
    }

    private static String getDate(Calendar calendar) {
        return String.format(Locale.US, "%d-%02d-%02d", calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1, calendar.get(Calendar.DAY_OF_MONTH));
    }
}
