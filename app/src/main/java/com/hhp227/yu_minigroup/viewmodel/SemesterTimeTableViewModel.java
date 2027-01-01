package com.hhp227.yu_minigroup.viewmodel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.TimetableRepository;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.List;

public class SemesterTimeTableViewModel extends ListViewModel<List<String>> {
    private final TimetableRepository mTimetableRepository;

    public SemesterTimeTableViewModel(TimetableRepository timetableRepository) {
        mTimetableRepository = timetableRepository;

        fetchDataTask();
    }

    private void fetchDataTask() {
        mTimetableRepository.getSemesterTimetableList(AppController.getInstance().getCookieManager().getCookie(EndPoint.LOGIN), new Callback() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> void onSuccess(T data) {
                setLoading(false);
                setItemList((List<List<String>>) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setLoading(true);
            }
        });
    }
}
