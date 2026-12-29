package com.hhp227.yu_minigroup.helper;

import android.annotation.SuppressLint;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class DateUtil {
    @SuppressLint("SimpleDateFormat")
    private static final DateFormat dateFormat = new SimpleDateFormat("yyyy.MM.dd a h:mm:ss");

    public static long getTimeStamp(String dateString) throws ParseException {
        Date date = dateFormat.parse(dateString);
        return date != null ? date.getTime() : 0;
    }

    public static String getDateString(long timeStamp) {
        return dateFormat.format(timeStamp);
    }

    @SuppressLint("SimpleDateFormat")
    public static String getShortDateString(long timeStamp) {
        return new SimpleDateFormat("yyyy.MM.dd").format(timeStamp);
    }

    // 회원관리 표의 좁은 칸에 맞춘 짧은 형식 (예: 2026.12.25 15:04)
    @SuppressLint("SimpleDateFormat")
    public static String getShortDateTimeString(long timeStamp) {
        return new SimpleDateFormat("yyyy.MM.dd HH:mm").format(timeStamp);
    }

    // 알림 목록의 경과 시간 (예: 5분 전). 일주일이 지나면 날짜로 표시한다
    @SuppressLint("SimpleDateFormat")
    public static String getRelativeTime(long timeStamp) {
        long minutes = (System.currentTimeMillis() - timeStamp) / 60000;

        if (minutes < 1) {
            return "방금 전";
        } else if (minutes < 60) {
            return minutes + "분 전";
        } else if (minutes < 60 * 24) {
            return minutes / 60 + "시간 전";
        } else if (minutes < 60 * 24 * 7) {
            return minutes / (60 * 24) + "일 전";
        }
        return new SimpleDateFormat("yyyy.MM.dd").format(timeStamp);
    }

    // date가 시작일과 종료일 사이에 있는지 본다 (모두 yyyy-MM-dd). 날짜가 없으면 false다
    public static boolean isBetween(String date, String startDate, String endDate) {
        return date != null && startDate != null && endDate != null && startDate.compareTo(date) <= 0 && endDate.compareTo(date) >= 0;
    }
}
