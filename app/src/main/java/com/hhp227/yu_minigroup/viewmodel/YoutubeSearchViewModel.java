package com.hhp227.yu_minigroup.viewmodel;

import android.net.Uri;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.dto.YouTubeItem;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class YoutubeSearchViewModel extends ListViewModel<YouTubeItem> {
    public static final String API_KEY = "AIzaSyCHF6p97aduruLMxgCuEVfFaKUiGPcMuOQ";

    private static final int LIMIT = 50;

    private final MutableLiveData<String> mQuery = new MutableLiveData<>("");

    public void setQuery(String query) {
        mQuery.postValue(query);
    }

    public LiveData<String> getQuery() {
        return mQuery;
    }

    public void refresh() {
        setQuery(mQuery.getValue());
    }

    public void requestData(String query) {
        Executors.newSingleThreadExecutor().execute(() -> fetchDataTask(query));
    }

    private void fetchDataTask(String query) {
        setLoading(true);
        AppController.getInstance().addToRequestQueue(new JsonObjectRequest(Request.Method.GET, EndPoint.URL_YOUTUBE_API + "?part=snippet&key=" + API_KEY + "&q=" + Uri.encode(query) + "&type=video&maxResults=" + LIMIT, null, response -> {
            try {
                setLoading(false);
                setItemList(parseItems(response));
            } catch (JSONException e) {
                setLoading(false);
                setMessage(e.getMessage());
            }
        }, error -> {
            setLoading(false);
            setMessage(error.getMessage());
        }));
    }

    // 채널이나 재생목록에는 videoId가 없다. 항목 하나 때문에 목록 전체가 안 나오지 않도록 건너뛴다
    static List<YouTubeItem> parseItems(JSONObject response) throws JSONException {
        List<YouTubeItem> youTubeItems = new ArrayList<>();
        JSONArray items = response.getJSONArray("items");

        for (int i = 0; i < items.length(); i++) {
            JSONObject jsonObject = items.getJSONObject(i);
            JSONObject id = jsonObject.optJSONObject("id");
            JSONObject snippet = jsonObject.optJSONObject("snippet");

            if (id == null || id.optString("videoId").isEmpty() || snippet == null) {
                continue;
            }
            JSONObject thumbnails = snippet.optJSONObject("thumbnails");
            JSONObject thumbnail = thumbnails != null ? thumbnails.optJSONObject("medium") : null;

            youTubeItems.add(new YouTubeItem(
                    id.getString("videoId"),
                    snippet.optString("publishedAt"),
                    snippet.optString("title"),
                    thumbnail != null ? thumbnail.optString("url") : null,
                    snippet.optString("channelTitle")
            ));
        }
        return youTubeItems;
    }
}
