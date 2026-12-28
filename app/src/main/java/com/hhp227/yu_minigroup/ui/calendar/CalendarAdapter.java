package com.hhp227.yu_minigroup.ui.calendar;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import com.hhp227.yu_minigroup.databinding.CalendarDayItemBinding;
import com.hhp227.yu_minigroup.databinding.CalendarWeekItemBinding;

import java.util.ArrayList;
import java.util.List;

public class CalendarAdapter extends BaseAdapter {
    private static final int TYPE_WEEK = 0;

    private static final int TYPE_DAY = 1;

    private static final String[] DAYS_OF_WEEK = {"일", "월", "화", "수", "목", "금", "토"};

    private final List<Day> mCurrentList = new ArrayList<>();

    public void submitList(List<Day> dayList) {
        mCurrentList.clear();
        mCurrentList.addAll(dayList);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return DAYS_OF_WEEK.length + mCurrentList.size();
    }

    @Override
    public Object getItem(int position) {
        return getItemViewType(position) == TYPE_WEEK ? DAYS_OF_WEEK[position] : mCurrentList.get(position - DAYS_OF_WEEK.length);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public int getViewTypeCount() {
        return 2;
    }

    @Override
    public int getItemViewType(int position) {
        return position < DAYS_OF_WEEK.length ? TYPE_WEEK : TYPE_DAY;
    }

    // 요일과 빈칸은 누를 수 없다
    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int position) {
        return getItemViewType(position) == TYPE_DAY && !((Day) getItem(position)).isEmpty();
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (getItemViewType(position) == TYPE_WEEK) {
            WeekHolder weekHolder;

            if (convertView == null) {
                CalendarWeekItemBinding binding = CalendarWeekItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
                convertView = binding.getRoot();
                weekHolder = new WeekHolder(binding);

                convertView.setTag(weekHolder);
            } else {
                weekHolder = (WeekHolder) convertView.getTag();
            }
            weekHolder.bind((String) getItem(position));
        } else {
            DayHolder dayHolder;

            if (convertView == null) {
                CalendarDayItemBinding binding = CalendarDayItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
                convertView = binding.getRoot();
                dayHolder = new DayHolder(binding);

                convertView.setTag(dayHolder);
            } else {
                dayHolder = (DayHolder) convertView.getTag();
            }
            dayHolder.bind((Day) getItem(position));
        }
        return convertView;
    }

    private static class WeekHolder {
        private final CalendarWeekItemBinding mBinding;

        public WeekHolder(CalendarWeekItemBinding binding) {
            this.mBinding = binding;
        }

        public void bind(String dayOfWeek) {
            mBinding.setDayOfWeek(dayOfWeek);
            mBinding.executePendingBindings();
        }
    }

    private static class DayHolder {
        private final CalendarDayItemBinding mBinding;

        public DayHolder(CalendarDayItemBinding binding) {
            this.mBinding = binding;
        }

        public void bind(Day day) {
            mBinding.setDay(day);
            mBinding.executePendingBindings();
        }
    }
}
