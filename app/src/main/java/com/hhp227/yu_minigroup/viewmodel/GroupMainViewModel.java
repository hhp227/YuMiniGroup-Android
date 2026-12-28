package com.hhp227.yu_minigroup.viewmodel;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.ArticleRepository;
import com.hhp227.yu_minigroup.data.GroupRepository;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.dto.RecentArticleItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class GroupMainViewModel extends ViewModel {
    private static final int RECENT_ARTICLE_LIMIT = 3;

    private final MutableLiveData<Boolean> mLoading = new MutableLiveData<>(false);

    private final MutableLiveData<List<Map.Entry<String, Object>>> mGroupItemList = new MutableLiveData<>();

    private final MutableLiveData<List<GroupItem>> mPopularGroupItemList = new MutableLiveData<>(Collections.emptyList());

    // 아직 불러오지 못했으면 null이고, 화면은 그동안 섹션을 숨긴다
    private final MutableLiveData<List<RecentArticleItem>> mRecentArticleItemList = new MutableLiveData<>();

    private final MutableLiveData<List<Map.Entry<String, GroupItem>>> mRecommendedGroupItemList = new MutableLiveData<>();

    private final MutableLiveData<String> mMessage = new MutableLiveData<>();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final GroupRepository mGroupRepository = new GroupRepository();

    private final ArticleRepository mArticleRepository = new ArticleRepository();

    // 새로고침이 겹치면 늦게 도착한 이전 응답은 버린다
    private int mRecentArticleRequestId, mRecommendedGroupRequestId;

    public GroupMainViewModel() {
        fetchDataTask();
    }

    public LiveData<Boolean> isLoading() {
        return mLoading;
    }

    public LiveData<List<Map.Entry<String, Object>>> getItemList() {
        return mGroupItemList;
    }

    public LiveData<List<GroupItem>> getPopularItemList() {
        return mPopularGroupItemList;
    }

    public LiveData<List<RecentArticleItem>> getRecentArticleItemList() {
        return mRecentArticleItemList;
    }

    public LiveData<List<Map.Entry<String, GroupItem>>> getRecommendedGroupItemList() {
        return mRecommendedGroupItemList;
    }

    public LiveData<String> getMessage() {
        return mMessage;
    }

    public User getUser() {
        return mPreferenceManager.getUser();
    }

    public void refresh() {
        fetchDataTask();
    }

    // 그룹이나 게시글 화면에서 돌아왔을 때 새로운 소식만 다시 읽는다
    public void refreshRecentArticleList() {
        List<Map.Entry<String, Object>> groupItemList = mGroupItemList.getValue();

        if (groupItemList != null && !groupItemList.isEmpty()) {
            fetchRecentArticleList(groupItemList);
        }
    }

    private void fetchDataTask() {
        mGroupRepository.getJoinedGroupList(getUser(), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                List<Map.Entry<String, Object>> groupItemList = (List<Map.Entry<String, Object>>) data;

                mLoading.postValue(false);
                mGroupItemList.postValue(groupItemList);
                if (groupItemList.isEmpty()) {
                    fetchPopularGroupList();
                } else {
                    fetchRecentArticleList(groupItemList);
                    fetchRecommendedGroupList(groupItemList.size());
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                mLoading.postValue(false);
                mMessage.postValue(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                mLoading.postValue(true);
            }
        });
    }

    private void fetchRecentArticleList(List<Map.Entry<String, Object>> groupItemList) {
        final int requestId = ++mRecentArticleRequestId;

        mArticleRepository.getRecentArticleList(groupItemList, RECENT_ARTICLE_LIMIT, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                if (requestId == mRecentArticleRequestId) {
                    mRecentArticleItemList.postValue((List<RecentArticleItem>) data);
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                if (requestId == mRecentArticleRequestId) {
                    mMessage.postValue(throwable.getMessage());
                }
            }

            @Override
            public void onLoading() {
            }
        });
    }

    // 추천은 부가 정보라 실패해도 알리지 않고 섹션만 숨긴 채로 둔다
    private void fetchRecommendedGroupList(int joinedCount) {
        final int requestId = ++mRecommendedGroupRequestId;

        mGroupRepository.getRecommendedGroupList(getUser(), joinedCount, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                if (requestId == mRecommendedGroupRequestId) {
                    mRecommendedGroupItemList.postValue((List<Map.Entry<String, GroupItem>>) data);
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                Log.e(GroupMainViewModel.class.getSimpleName(), "추천 모임 조회 실패", throwable);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void fetchPopularGroupList() {
        mGroupRepository.getPopularGroupList(AppController.getInstance().getCookieManager().getCookie(EndPoint.LOGIN), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mLoading.postValue(false);
                mPopularGroupItemList.postValue((List<GroupItem>) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                mLoading.postValue(false);
                mPopularGroupItemList.postValue(Collections.emptyList());
                mMessage.postValue(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                mLoading.postValue(true);
            }
        });
    }
}