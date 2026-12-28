package com.hhp227.yu_minigroup.data.remote;

import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;

import com.android.volley.Request;
import com.android.volley.Response;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.StringRequest;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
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
                    map.put("startDate", startDt.substring(0, 10));
                    map.put("endDate", endDt.length() >= 10 ? endDt.substring(0, 10) : startDt.substring(0, 10));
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

    // 선택한 달에 걸쳐 있는 그룹 일정을 시작일 순으로 가져온다
    public void getGroupSchedule(String groupKey, int year, int month, Callback callback) {
        List<Map<String, String>> scheduleList = new ArrayList<>();
        String yearMonth = String.format(Locale.US, "%d-%02d", year, month);

        if (!TextUtils.isEmpty(groupKey)) {
            callback.onLoading();
            FirebaseDatabase.getInstance().getReference("Schedules").child(groupKey).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                        String startDate = getString(snapshot, "startDate");
                        String endDate = getString(snapshot, "endDate");

                        // yyyy-MM-dd 문자열 비교
                        if (startDate.length() == 10 && endDate.length() == 10 && startDate.substring(0, 7).compareTo(yearMonth) <= 0 && endDate.substring(0, 7).compareTo(yearMonth) >= 0) {
                            Map<String, String> map = new HashMap<>();

                            map.put("key", snapshot.getKey());
                            map.put("uid", getString(snapshot, "uid"));
                            map.put("name", getString(snapshot, "name"));
                            map.put("startDate", startDate);
                            map.put("endDate", endDate);
                            map.put("date", getPeriod(startDate, endDate));
                            map.put("content", getString(snapshot, "content"));
                            scheduleList.add(map);
                        }
                    }
                    Collections.sort(scheduleList, (o1, o2) -> o1.get("startDate").compareTo(o2.get("startDate")));
                    callback.onSuccess(scheduleList);
                }

                @Override
                public void onCancelled(@NonNull DatabaseError databaseError) {
                    callback.onFailure(databaseError.toException());
                }
            });
        } else {
            callback.onSuccess(scheduleList);
        }
    }

    public void addGroupSchedule(String groupKey, User user, String content, String startDate, String endDate, Callback callback) {
        if (!TextUtils.isEmpty(groupKey) && user != null && !TextUtils.isEmpty(user.getUid())) {
            Map<String, Object> map = new HashMap<>();

            map.put("uid", user.getUid());
            map.put("name", user.getName());
            map.put("content", content);
            map.put("startDate", startDate);
            map.put("endDate", endDate);
            map.put("timestamp", System.currentTimeMillis());
            callback.onLoading();
            FirebaseDatabase.getInstance().getReference("Schedules").child(groupKey).push().setValue(map)
                    .addOnSuccessListener(unused -> callback.onSuccess(startDate))
                    .addOnFailureListener(callback::onFailure);
        } else {
            callback.onFailure(new Exception("그룹 정보가 없습니다."));
        }
    }

    public void removeGroupSchedule(String groupKey, String scheduleKey, Callback callback) {
        // 빈 경로로 지우면 그룹의 일정이 통째로 지워진다
        if (!TextUtils.isEmpty(groupKey) && !TextUtils.isEmpty(scheduleKey)) {
            callback.onLoading();
            FirebaseDatabase.getInstance().getReference("Schedules").child(groupKey).child(scheduleKey).removeValue()
                    .addOnSuccessListener(unused -> callback.onSuccess(true))
                    .addOnFailureListener(callback::onFailure);
        } else {
            callback.onFailure(new Exception("일정 정보가 없습니다."));
        }
    }

    private static String getString(DataSnapshot dataSnapshot, String key) {
        Object value = dataSnapshot.child(key).getValue();
        return value != null ? value.toString() : "";
    }
}
