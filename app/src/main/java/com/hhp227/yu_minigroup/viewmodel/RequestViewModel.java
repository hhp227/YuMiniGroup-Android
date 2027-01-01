package com.hhp227.yu_minigroup.viewmodel;

import android.webkit.CookieManager;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.GroupRepository;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;

public class RequestViewModel extends ListViewModel<Map.Entry<String, GroupItem>> {
    private static final int LIMIT = 100;

    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final GroupRepository mGroupRepository;

    public RequestViewModel(GroupRepository groupRepository) {
        mGroupRepository = groupRepository;

        fetchNextPage();
    }

    public void fetchGroupList(int offset) {
        mGroupRepository.getJoinRequestGroupList(mPreferenceManager.getUser(), offset, LIMIT, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                List<Map.Entry<String, GroupItem>> groupItemList = (List<Map.Entry<String, GroupItem>>) data;

                setLoading(false);
                if (getItemList().getValue() != null && getItemList().getValue().size() != groupItemList.size()) {
                    setItemList(mergedList(getItemList().getValue(), groupItemList));
                    setOffset(getOffset() + LIMIT);
                } else {
                    setItemList(groupItemList);
                    setOffset(getOffset() + LIMIT); // 1로 되돌리면 스크롤로 다시 읽을 때 첫 로딩 화면이 목록을 덮는다
                }
                setEndReached(groupItemList.isEmpty());
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setLoading(true);
                setRequestMore(offset > 1);
            }
        });
    }

    public void fetchNextPage() {
        setRequestMore(!mGroupRepository.isStopRequestMore());
        if (!mGroupRepository.isStopRequestMore()) {
            fetchGroupList(getOffset());
        }
    }

    public void refresh() {
        mGroupRepository.setLastKey(null);
        Executors.newSingleThreadExecutor().execute(() -> {
            setOffset(1);
            setItemList(Collections.emptyList());
            setRequestMore(true);
            setEndReached(false);
            fetchGroupList(getOffset());
        });
    }

    private List<Map.Entry<String, GroupItem>> mergedList(List<Map.Entry<String, GroupItem>> existingList, List<Map.Entry<String, GroupItem>> newList) {
        return new ArrayList<Map.Entry<String, GroupItem>>() {
            {
                addAll(existingList);
                addAll(newList);
            }
        };
    }
}