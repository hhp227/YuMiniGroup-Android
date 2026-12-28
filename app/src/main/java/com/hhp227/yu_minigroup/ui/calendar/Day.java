package com.hhp227.yu_minigroup.ui.calendar;

import com.hhp227.yu_minigroup.helper.DateUtil;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class Day {
    private final int mYear;

    private final int mMonth;

    private final int mDay;

    // 이 날에 걸쳐 있는 일정이 있으면 달력에 점을 찍는다
    private boolean mHasGroupSchedule;

    private boolean mHasAcademicSchedule;

    private boolean mIsSelected;

    // 1일 앞의 빈칸은 day가 0이다
    public Day(int year, int month, int day) {
        this.mYear = year;
        this.mMonth = month;
        this.mDay = day;
    }

    public int getYear() {
        return mYear;
    }

    public int getMonth() {
        return mMonth;
    }

    public int getDay() {
        return mDay;
    }

    public boolean isEmpty() {
        return mDay == 0;
    }

    public boolean isToday() {
        Calendar calendar = Calendar.getInstance();

        return mYear == calendar.get(Calendar.YEAR) && mMonth == calendar.get(Calendar.MONTH) && mDay == calendar.get(Calendar.DAY_OF_MONTH);
    }

    public boolean hasGroupSchedule() {
        return mHasGroupSchedule;
    }

    public boolean hasAcademicSchedule() {
        return mHasAcademicSchedule;
    }

    public boolean isSelected() {
        return mIsSelected;
    }

    // yyyy-MM-dd
    public String getDate() {
        return String.format(Locale.US, "%d-%02d-%02d", mYear, mMonth + 1, mDay);
    }

    private void setSchedule(List<Map<String, String>> scheduleList) {
        String date = getDate();

        for (Map<String, String> schedule : scheduleList) {
            if (DateUtil.isBetween(date, schedule.get("startDate"), schedule.get("endDate"))) {
                // key는 그룹 일정에만 있다
                if (schedule.get("key") != null) {
                    mHasGroupSchedule = true;
                } else {
                    mHasAcademicSchedule = true;
                }
            }
        }
    }

    // 달력에 표시할 한 달치 칸. 첫 줄은 1일의 요일만큼 빈칸으로 시작한다
    public static List<Day> getDayList(Calendar calendar, List<Map<String, String>> scheduleList, String selectedDate) {
        List<Day> dayList = new ArrayList<>();
        int year = calendar.get(Calendar.YEAR);
        int month = calendar.get(Calendar.MONTH);
        Calendar firstDay = Calendar.getInstance();

        firstDay.clear();
        firstDay.set(year, month, 1);
        for (int i = Calendar.SUNDAY; i < firstDay.get(Calendar.DAY_OF_WEEK); i++) {
            dayList.add(new Day(0, 0, 0));
        }
        for (int i = 1; i <= firstDay.getActualMaximum(Calendar.DAY_OF_MONTH); i++) {
            Day day = new Day(year, month, i);

            day.mIsSelected = day.getDate().equals(selectedDate);
            if (scheduleList != null) {
                day.setSchedule(scheduleList);
            }
            dayList.add(day);
        }
        return dayList;
    }
}
