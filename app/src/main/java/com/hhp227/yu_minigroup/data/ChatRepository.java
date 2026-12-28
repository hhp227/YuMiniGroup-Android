package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.remote.ChatRemoteDataSource;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;

public class ChatRepository {
    private final ChatRemoteDataSource mChatRemoteDataSource = new ChatRemoteDataSource();

    public void fetchChatRoomList(String currentUserUid, Callback callback) {
        mChatRemoteDataSource.fetchChatRoomList(currentUserUid, callback);
    }

    public void fetchMessageList(String currentUserUid, String receiver, boolean isGroupChat, String cursor, int limit, Callback callback) {
        mChatRemoteDataSource.fetchMessageList(currentUserUid, receiver, isGroupChat, cursor, limit, callback);
    }

    public void observeNewMessages(String currentUserUid, String receiver, boolean isGroupChat, String afterKey, Callback callback) {
        mChatRemoteDataSource.observeNewMessages(currentUserUid, receiver, isGroupChat, afterKey, callback);
    }

    public void removeMessageObserver() {
        mChatRemoteDataSource.removeMessageObserver();
    }

    public void observeReadStatus(String currentUserUid, String receiver, boolean isGroupChat, Callback callback) {
        mChatRemoteDataSource.observeReadStatus(currentUserUid, receiver, isGroupChat, callback);
    }

    public void removeReadStatusObserver() {
        mChatRemoteDataSource.removeReadStatusObserver();
    }

    public void markAsRead(String currentUserUid, String receiver, boolean isGroupChat, String messageKey) {
        mChatRemoteDataSource.markAsRead(currentUserUid, receiver, isGroupChat, messageKey);
    }

    public String sendMessage(User user, String receiver, boolean isGroupChat, String text) {
        return mChatRemoteDataSource.sendMessage(user, receiver, isGroupChat, text);
    }

    public void leaveChatRoom(String currentUserUid, String receiver, Callback callback) {
        mChatRemoteDataSource.leaveChatRoom(currentUserUid, receiver, callback);
    }
}
