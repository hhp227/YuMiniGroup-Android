package com.hhp227.yu_minigroup.viewmodel;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.VolleyLog;
import com.android.volley.toolbox.StringRequest;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Tab2ViewModel extends ViewModel {
    // 학사일정 페이지는 AngularJS로 그려지고, 1년치 일정이 `var calData = [...]` JSON으로 페이지에 박혀 내려온다.
    private static final Pattern CAL_DATA_PATTERN = Pattern.compile("var\\s+calData\\s*=\\s*(\\[.*?\\])\\s*;", Pattern.DOTALL);

    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<List<Map<String, String>>> mItemList = new MutableLiveData<>(Collections.emptyList());

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final MutableLiveData<Calendar> mCalendar = new MutableLiveData<>(Calendar.getInstance());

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
        String year = String.valueOf(calendar.get(Calendar.YEAR));
        String month = String.format("%02d", calendar.get(Calendar.MONTH) + 1);
        String yearMonth = year + "-" + month;
        String endPoint = EndPoint.URL_SCHEDULE.replace("{YEAR}", year);

        mLoading.postValue(true);
        AppController.getInstance().addToRequestQueue(new StringRequest(Request.Method.GET, endPoint, new Response.Listener<String>() {
            @Override
            public void onResponse(String response) {
                try {
                    List<Map<String, String>> list = new ArrayList<>();
                    Matcher matcher = CAL_DATA_PATTERN.matcher(response);

                    list.add(new HashMap<>()); // 0번은 달력 헤더 자리
                    if (matcher.find()) {
                        JSONArray calData = new JSONArray(matcher.group(1));

                        for (int i = 0; i < calData.length(); i++) {
                            JSONObject item = calData.getJSONObject(i);
                            String startDt = item.optString("startDt");
                            String endDt = item.optString("endDt", startDt);

                            // 선택한 달에 걸쳐 있는 일정만 (yyyy-MM-dd 문자열 비교)
                            if (startDt.length() >= 10 && startDt.substring(0, 7).compareTo(yearMonth) <= 0 && endDt.substring(0, 7).compareTo(yearMonth) >= 0) {
                                Map<String, String> map = new HashMap<>();

                                map.put("date", getPeriod(startDt, endDt));
                                map.put("content", item.optString("text"));
                                list.add(map);
                            }
                        }
                    } else {
                        Log.w("Tab2ViewModel", "학사일정 데이터를 찾지 못했습니다: " + endPoint);
                    }
                    mLoading.postValue(false);
                    mItemList.postValue(list);
                } catch (Exception e) {
                    mLoading.postValue(false);
                    mItemList.postValue(Collections.singletonList(new HashMap<>()));
                    mMessage.postValue(e.getMessage());
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                // 연결 실패는 메시지가 null이라 조건을 걸면 로딩이 끝나지 않고 달력도 사라진다.
                VolleyLog.e("%s", error.getMessage());
                mLoading.postValue(false);
                mItemList.postValue(Collections.singletonList(new HashMap<>()));
                mMessage.postValue(error.getMessage() != null ? error.getMessage() : "학사일정을 불러오지 못했습니다.");
            }
        }));
    }

    // 2026-03-03 → 03.03, 기간이면 03.30 ~ 04.08
    private static String getPeriod(String startDt, String endDt) {
        String start = startDt.substring(5, 10).replace("-", ".");
        String end = endDt.length() >= 10 ? endDt.substring(5, 10).replace("-", ".") : start;

        return startDt.equals(endDt) ? start : start + " ~ " + end;
    }
}
