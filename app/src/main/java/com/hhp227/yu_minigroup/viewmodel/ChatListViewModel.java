package com.hhp227.yu_minigroup.viewmodel;

import android.os.Handler;
import android.os.Looper;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.ChatRepository;
import com.hhp227.yu_minigroup.dto.ChatRoomItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.List;

public class ChatListViewModel extends ListViewModel<ChatRoomItem> {
    // 메시지 하나에도 여러 곳이 함께 바뀌므로 잠깐 모았다가 한 번만 다시 읽는다
    private static final long REFRESH_DELAY_MILLIS = 300;

    private final ChatRepository mChatRepository;

    private final User mUser = AppController.getInstance().getPreferenceManager().getUser();

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private boolean mRefreshScheduled;

    private int mRequestId;

    public ChatListViewModel(ChatRepository chatRepository) {
        mChatRepository = chatRepository;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        removeChatRoomListObserver();
    }

    // 메시지를 주고받거나 읽으면 목록을 다시 읽는다
    public void observeChatRoomList() {
        if (mUser != null) {
            mChatRepository.observeChatRoomList(mUser.getUid(), this::scheduleRefresh);
        }
    }

    public void removeChatRoomListObserver() {
        mChatRepository.removeChatRoomListObserver();
        mHandler.removeCallbacksAndMessages(null);
        mRefreshScheduled = false;
    }

    private void scheduleRefresh() {
        if (!mRefreshScheduled) {
            mRefreshScheduled = true;
            mHandler.postDelayed(() -> {
                mRefreshScheduled = false;
                fetchChatRoomList();
            }, REFRESH_DELAY_MILLIS);
        }
    }

    public void fetchChatRoomList() {
        if (mUser != null) {
            // 먼저 시작한 읽기가 늦게 끝나도 최신 목록을 덮지 않게 한다
            int requestId = ++mRequestId;

            mChatRepository.fetchChatRoomList(mUser.getUid(), new Callback() {
                @SuppressWarnings("unchecked")
                @Override
                public <T> void onSuccess(T data) {
                    if (requestId == mRequestId) {
                        setLoading(false);
                        setItemList((List<ChatRoomItem>) data);
                    }
                }

                @Override
                public void onFailure(Throwable throwable) {
                    if (requestId == mRequestId) {
                        setLoading(false);
                        setMessage("채팅 목록을 불러오지 못했습니다.");
                    }
                }

                @Override
                public void onLoading() {
                    List<ChatRoomItem> chatRoomItemList = getItemList().getValue();

                    // 채팅방에서 돌아와 다시 읽을 때는 보이던 목록을 그대로 둔다
                    setLoading(chatRoomItemList == null || chatRoomItemList.isEmpty());
                }
            });
        }
    }
}
