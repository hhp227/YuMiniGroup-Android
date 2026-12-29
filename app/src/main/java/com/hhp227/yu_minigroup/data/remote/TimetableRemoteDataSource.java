package com.hhp227.yu_minigroup.data.remote;

import com.android.volley.Request;
import com.android.volley.toolbox.StringRequest;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.helper.Callback;

import net.htmlparser.jericho.Element;
import net.htmlparser.jericho.HTMLElementName;
import net.htmlparser.jericho.Source;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class TimetableRemoteDataSource {
    private static final int MAX_ROW = 26;

    private static final int MAX_COLUMN = 6;

    private static final String ERROR_MESSAGE = "시간표를 불러오지 못했습니다.";

    /*학기 시간표 페이지를 파싱하여 행 단위의 텍스트 리스트로 반환, 첫번째 행은 요일 헤더*/
    public void getSemesterTimetableList(String cookie, Callback callback) {
        callback.onLoading();
        AppController.getInstance().addToRequestQueue(new StringRequest(Request.Method.GET, EndPoint.TIMETABLE, response -> {
            Element timetable = new Source(response).getFirstElementByClass("bbslist");

            if (timetable != null) {
                callback.onSuccess(parseTable(timetable));
            } else {
                callback.onFailure(new Exception(ERROR_MESSAGE));
            }
        }, error -> callback.onFailure(new Exception(ERROR_MESSAGE, error))) {
            @Override
            public Map<String, String> getHeaders() {
                Map<String, String> headers = new HashMap<>();

                if (cookie != null) {
                    headers.put("Cookie", cookie);
                }
                return headers;
            }
        });
    }

    private List<List<String>> parseTable(Element timetable) {
        return timetable.getAllElements(HTMLElementName.TR).stream()
                .limit(MAX_ROW)
                .map(this::parseRow)
                .collect(Collectors.toList());
    }

    private List<String> parseRow(Element row) {
        return row.getChildElements().stream()
                .limit(MAX_COLUMN)
                .map(element -> element.getTextExtractor().toString())
                .collect(Collectors.toList());
    }
}
