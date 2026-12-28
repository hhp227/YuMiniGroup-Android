package com.hhp227.yu_minigroup.ui.calendar;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import com.hhp227.yu_minigroup.databinding.CalendarViewBinding;

import java.util.Calendar;
import java.util.List;
import java.util.Map;

public class ExtendedCalendarView extends LinearLayout {
    private final CalendarAdapter mAdapter = new CalendarAdapter();

    private final CalendarViewBinding mBinding;

    public interface OnDayClickListener {
        // yyyy-MM-dd
        void onDayClick(String date);
    }

    public ExtendedCalendarView(Context context) {
        this(context, null);
    }

    public ExtendedCalendarView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ExtendedCalendarView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setOrientation(VERTICAL);
        mBinding = CalendarViewBinding.inflate(LayoutInflater.from(context), this, true);

        mBinding.gvCalendar.setAdapter(mAdapter);
    }

    public void setCalendar(Calendar calendar, List<Map<String, String>> scheduleList, String selectedDate) {
        if (calendar != null) {
            mBinding.setCalendar(calendar);
            mBinding.executePendingBindings();
            mAdapter.submitList(Day.getDayList(calendar, scheduleList, selectedDate));
        }
    }

    public void setOnMonthClickListener(OnClickListener onPrevClickListener, OnClickListener onNextClickListener) {
        mBinding.setOnPrevClick(onPrevClickListener);
        mBinding.setOnNextClick(onNextClickListener);
    }

    public void setOnDayClickListener(OnDayClickListener listener) {
        mBinding.gvCalendar.setOnItemClickListener((parent, view, position, id) -> listener.onDayClick(((Day) mAdapter.getItem(position)).getDate()));
    }
}
