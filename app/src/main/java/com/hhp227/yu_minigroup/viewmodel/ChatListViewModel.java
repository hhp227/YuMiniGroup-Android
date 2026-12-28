package com.hhp227.yu_minigroup.viewmodel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.ChatRepository;
import com.hhp227.yu_minigroup.dto.ChatRoomItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

import java.util.List;

public class ChatListViewModel extends ListViewModel<ChatRoomItem> {
    private final ChatRepository mChatRepository = new ChatRepository();

    private final User mUser = AppController.getInstance().getPreferenceManager().getUser();

    public void fetchChatRoomList() {
        if (mUser != null) {
            mChatRepository.fetchChatRoomList(mUser.getUid(), new Callback() {
                @SuppressWarnings("unchecked")
                @Override
                public <T> void onSuccess(T data) {
                    setLoading(false);
                    setItemList((List<ChatRoomItem>) data);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    setLoading(false);
                    setMessage("채팅 목록을 불러오지 못했습니다.");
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
