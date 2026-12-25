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

    // 회원관리 표의 좁은 칸에 맞춘 짧은 형식 (예: 2026.12.25 15:04)
    @SuppressLint("SimpleDateFormat")
    public static String getShortDateTimeString(long timeStamp) {
        return new SimpleDateFormat("yyyy.MM.dd HH:mm").format(timeStamp);
    }
}