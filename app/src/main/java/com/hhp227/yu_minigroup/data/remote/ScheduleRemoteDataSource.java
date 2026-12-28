package com.hhp227.yu_minigroup.data.remote;

import android.util.Log;

import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.helper.Callback;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ScheduleRemoteDataSource {
    // 학사일정 페이지는 AngularJS로 그려지고, 1년치 일정이 `var calData = [...]` JSON으로 페이지에 박혀 내려온다.
    private static final Pattern CAL_DATA_PATTERN = Pattern.compile("var\\s+calData\\s*=\\s*(\\[.*?\\])\\s*;", Pattern.DOTALL);

    // 선택한 달에 걸쳐 있는 학사일정을 가져온다
    public void getAcademicSchedule(int year, int month, Callback callback) {
        String endPoint = EndPoint.URL_SCHEDULE.replace("{YEAR}", String.valueOf(year));
        StringRequest stringRequest = new StringRequest(Request.Method.GET, endPoint, new Response.Listener<String>() {
            @Override
            public void onResponse(String response) {
                try {
                    callback.onSuccess(parseSchedule(response, String.format(Locale.US, "%d-%02d", year, month)));
                } catch (Exception e) {
                    Log.e("ScheduleRemoteDataSource", "학사일정 형식 오류: " + endPoint, e);
                    callback.onFailure(new Exception("학사일정을 불러오지 못했습니다."));
                }
            }
        }, new Response.ErrorListener() {
            @Override
            public void onErrorResponse(VolleyError error) {
                callback.onFailure(error);
            }
        });

        callback.onLoading();
        AppController.getInstance().addToRequestQueue(stringRequest);
    }

    private static List<Map<String, String>> parseSchedule(String response, String yearMonth) throws JSONException {
        List<Map<String, String>> list = new ArrayList<>();
        Matcher matcher = CAL_DATA_PATTERN.matcher(response);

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
            throw new JSONException("calData를 찾지 못했습니다.");
        }
        return list;
    }

    // 2026-03-03 → 03.03, 기간이면 03.30 ~ 04.08
    private static String getPeriod(String startDt, String endDt) {
        String start = startDt.substring(5, 10).replace("-", ".");
        String end = endDt.length() >= 10 ? endDt.substring(5, 10).replace("-", ".") : start;

        return startDt.equals(endDt) ? start : start + " ~ " + end;
    }
}
