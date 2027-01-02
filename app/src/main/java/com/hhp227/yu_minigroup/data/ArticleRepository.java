package com.hhp227.yu_minigroup.data;

import android.graphics.Bitmap;

import com.hhp227.yu_minigroup.data.remote.ArticleRemoteDataSource;
import com.hhp227.yu_minigroup.dto.PollItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.dto.YouTubeItem;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.List;
import java.util.Map;

public class ArticleRepository {
    private final ArticleRemoteDataSource mArticleRemoteDataSource;

    /**
     * 그룹 하나에 묶이지 않는 조회(getRecentArticleList) 전용. 나머지 메서드는 그룹을 지정해 만든 객체로 호출해야 한다.
     */
    public ArticleRepository() {
        this(null, null);
    }

    public ArticleRepository(String groupId, String key) {
        this.mArticleRemoteDataSource = new ArticleRemoteDataSource(groupId, key);
    }

    public boolean isStopRequestMore() {
        return mArticleRemoteDataSource.isStopRequestMore();
    }

    public void setLastKey(String lastKey) {
        mArticleRemoteDataSource.setLastKey(lastKey);
    }

    public void getArticleList(String cookie, int limit, Callback callback) {
        mArticleRemoteDataSource.getArticleList(cookie, limit, callback);
    }

    public void getRecentArticleList(List<Map.Entry<String, Object>> groupItemList, int limit, Callback callback) {
        mArticleRemoteDataSource.getRecentArticleList(groupItemList, limit, callback);
    }

    public void getArticleData(String articleKey, Callback callback) {
        mArticleRemoteDataSource.getArticleData(articleKey, callback);
    }

    public void addArticle(User user, String title, String content, List<String> imageList, YouTubeItem youTubeItem, PollItem pollItem, Callback callback) {
        mArticleRemoteDataSource.addArticle(user, title, content, imageList, youTubeItem, pollItem, callback);
    }

    public void setArticle(String articleKey, String title, String content, List<String> imageList, YouTubeItem youTubeItem, PollItem pollItem, Callback callback) {
        mArticleRemoteDataSource.setArticle(articleKey, title, content, imageList, youTubeItem, pollItem, callback);
    }

    public void removeArticle(String articleKey, Callback callback) {
        mArticleRemoteDataSource.removeArticle(articleKey, callback);
    }

    public void setPollListener(String articleKey, Callback callback) {
        mArticleRemoteDataSource.setPollListener(articleKey, callback);
    }

    public void removePollListener() {
        mArticleRemoteDataSource.removePollListener();
    }

    public void vote(String articleKey, String uid, long pollCreatedAt, Integer optionIndex, Callback callback) {
        mArticleRemoteDataSource.vote(articleKey, uid, pollCreatedAt, optionIndex, callback);
    }

    public void addArticleImage(String cookie, Bitmap bitmap, Callback callback) {
        mArticleRemoteDataSource.addArticleImage(cookie, bitmap, callback);
    }
}
