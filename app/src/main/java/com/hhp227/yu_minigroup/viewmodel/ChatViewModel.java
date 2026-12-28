package com.hhp227.yu_minigroup.viewmodel;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.ChatRepository;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.dto.ReadStatus;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.NotificationHelper;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ChatViewModel extends ViewModel {
    private static final int LIMIT = 15;

    public final MutableLiveData<String> inputMessage;

    private final MutableLiveData<List<MessageItem>> mMessageItemList = new MutableLiveData<>(Collections.emptyList());

    private final List<MessageItem> mMessageItems = new ArrayList<>();

    private final MutableLiveData<ScrollEvent> mScrollEvent = new MutableLiveData<>();

    private final MutableLiveData<Boolean> mIsLeft = new MutableLiveData<>(false);

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final ChatRepository mChatRepository = new ChatRepository();

    private final NotificationRepository mNotificationRepository = new NotificationRepository();

    private final SavedStateHandle mSavedStateHandle;

    private String mReceiver;

    private boolean mIsGroupChat;

    private String mCursor;

    private boolean mHasRequestedMore;

    // 실시간 수신, 내가 보낸 메시지, 페이지 조회에서 같은 메시지가 겹치지 않도록 거른다
    private final Set<String> mMessageKeys = new HashSet<>();

    private boolean mIsInitialPageLoading;

    private boolean mIsInitialPageLoaded;

    private boolean mIsCleared;

    // 읽음 기록을 받지 못하면 null이고, 이때는 안 읽은 사람 수를 표시하지 않는다
    private ReadStatus mReadStatus;

    // 채팅방이 화면에 보이는 동안에만 읽은 것으로 처리한다
    private boolean mIsReading;

    private String mLastReadKey;

    public ChatViewModel(SavedStateHandle savedStateHandle) {
        mSavedStateHandle = savedStateHandle;
        mReceiver = savedStateHandle.get("uid");
        Boolean isGroupChat = savedStateHandle.get("grp_chat");
        mIsGroupChat = isGroupChat != null && isGroupChat;
        inputMessage = savedStateHandle.getLiveData("inputMessage", "");

        if (mReceiver != null) {
            observeReadStatus();
            fetchInitialPage();
        }
    }

    public User getUser() {
        return mPreferenceManager.getUser();
    }

    public LiveData<List<MessageItem>> getMessageItemList() {
        return mMessageItemList;
    }

    public LiveData<ScrollEvent> getScrollEvent() {
        return mScrollEvent;
    }

    public LiveData<Boolean> isLeft() {
        return mIsLeft;
    }

    public LiveData<InputMessageFormState> getMessageFormState() {
        return mSavedStateHandle.getLiveData("messageFormState");
    }

    public boolean hasRequestedMore() {
        return mHasRequestedMore;
    }

    public void keepNotificationAsRead() {
        if (mReceiver != null && getUser() != null) {
            mNotificationRepository.keepAsRead(getUser().getUid(), NotificationHelper.getChatKey(mReceiver));
        }
    }

    public void removeNotificationObserver() {
        mNotificationRepository.removeObserver();
    }

    public void resumeReading() {
        mIsReading = true;
        markAsRead();
    }

    public void pauseReading() {
        mIsReading = false;
    }

    public void fetchInitialPage() {
        if (mReceiver != null && !mIsInitialPageLoading && !mIsInitialPageLoaded) {
            mIsInitialPageLoading = true;
            fetchMessageList(null);
        }
    }

    public void fetchPreviousPage() {
        if (!mHasRequestedMore && mCursor != null) {
            mHasRequestedMore = true;
            fetchMessageList(mCursor);
            mCursor = null;
        }
    }

    public void actionSend() {
        String message = inputMessage.getValue();

        if (TextUtils.isEmpty(message) || message.trim().length() == 0) {
            mSavedStateHandle.set("messageFormState", new InputMessageFormState("메시지를 입력하세요."));
            return;
        }
        if (mReceiver == null) {
            mSavedStateHandle.set("messageFormState", new InputMessageFormState("채팅 대상 정보가 없습니다."));
            return;
        }
        String trimmedMessage = message.trim();

        String key = mChatRepository.sendMessage(getUser(), mReceiver, mIsGroupChat, trimmedMessage);

        if (key != null && mMessageKeys.add(key)) {
            addSentMessage(key, trimmedMessage);
        }
        inputMessage.setValue("");
    }

    public void leaveChatRoom() {
        mChatRepository.leaveChatRoom(getUser().getUid(), mReceiver, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mIsLeft.setValue(true);
            }

            @Override
            public void onFailure(Throwable throwable) {
                mSavedStateHandle.set("messageFormState", new InputMessageFormState("채팅방을 나가지 못했습니다."));
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void addSentMessage(String key, String message) {
        User user = getUser();
        MessageItem messageItem = new MessageItem(user.getUid(), user.getName(), message, "text", false, System.currentTimeMillis());

        messageItem.setKey(key);
        mMessageItems.add(messageItem);
        updateMessageItemList();
        mScrollEvent.setValue(new ScrollEvent(true, 0, mMessageItems.size(), false, false));
    }

    private void updateMessageItemList() {
        updateUnreadCount();
        mMessageItemList.setValue(new ArrayList<>(mMessageItems));
        markAsRead();
    }

    // 표시할 값이 바뀐 메시지가 있으면 true
    private boolean updateUnreadCount() {
        boolean isChanged = false;

        if (mReadStatus != null) {
            for (MessageItem messageItem : mMessageItems) {
                int unreadCount = mReadStatus.getUnreadCount(messageItem, getUser().getUid());

                if (messageItem.getUnreadCount() != unreadCount) {
                    messageItem.setUnreadCount(unreadCount);
                    isChanged = true;
                }
            }
        }
        return isChanged;
    }

    // 마지막 메시지까지 읽었다고 기록한다. 이미 기록한 위치보다 뒤로 돌아가지 않는다
    private void markAsRead() {
        if (mIsReading && !mMessageItems.isEmpty()) {
            String key = mMessageItems.get(mMessageItems.size() - 1).getKey();

            if (mLastReadKey == null || mLastReadKey.compareTo(key) < 0) {
                mLastReadKey = key;
                mChatRepository.markAsRead(getUser().getUid(), mReceiver, mIsGroupChat, key);
            }
        }
    }

    private void observeReadStatus() {
        mChatRepository.observeReadStatus(getUser().getUid(), mReceiver, mIsGroupChat, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mReadStatus = (ReadStatus) data;
                if (updateUnreadCount()) {
                    mMessageItemList.setValue(new ArrayList<>(mMessageItems));
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                // 안 읽은 사람 수만 표시하지 않고 채팅은 그대로 쓸 수 있게 한다
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void observeNewMessages(String afterKey) {
        mChatRepository.observeNewMessages(getUser().getUid(), mReceiver, mIsGroupChat, afterKey, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                Map.Entry<String, MessageItem> entry = (Map.Entry<String, MessageItem>) data;

                if (entry.getKey() == null || entry.getValue() == null || !mMessageKeys.add(entry.getKey())) {
                    return;
                }
                entry.getValue().setKey(entry.getKey());
                mMessageItems.add(entry.getValue());
                updateMessageItemList();
                mScrollEvent.setValue(new ScrollEvent(false, 1, mMessageItems.size(), false, true));
            }

            @Override
            public void onFailure(Throwable throwable) {
                mSavedStateHandle.set("messageFormState", new InputMessageFormState(throwable.getMessage()));
            }

            @Override
            public void onLoading() {
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        mIsCleared = true;
        mChatRepository.removeMessageObserver();
        mChatRepository.removeReadStatusObserver();
    }

    private void fetchMessageList(final String previousCursor) {
        mChatRepository.fetchMessageList(getUser().getUid(), mReceiver, mIsGroupChat, previousCursor, LIMIT, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                List<Map.Entry<String, MessageItem>> messageItemList = (List<Map.Entry<String, MessageItem>>) data;
                int addedCount = 0;
                String newCursor = null;
                String lastKey = null;

                for (Map.Entry<String, MessageItem> entry : messageItemList) {
                    String key = entry.getKey();
                    MessageItem messageItem = entry.getValue();

                    if (key == null || messageItem == null) {
                        continue;
                    }
                    if (newCursor == null) {
                        newCursor = key;
                    }
                    lastKey = key;
                    if (!mMessageKeys.add(key)) {
                        continue;
                    }
                    // 조회 중에 새 메시지가 뒤에 추가될 수 있으므로 지난 메시지는 항상 맨 앞부터 채운다
                    messageItem.setKey(key);
                    mMessageItems.add(addedCount, messageItem);
                    addedCount++;
                }
                mHasRequestedMore = false;
                if (newCursor != null) {
                    mCursor = newCursor;
                }
                if (addedCount > 0) {
                    updateMessageItemList();
                    mScrollEvent.setValue(new ScrollEvent(previousCursor == null, addedCount, mMessageItems.size(), previousCursor != null, false));
                }
                if (previousCursor == null) {
                    mIsInitialPageLoading = false;
                    mIsInitialPageLoaded = true;
                    if (!mIsCleared) {
                        observeNewMessages(lastKey);
                    }
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                mHasRequestedMore = false;
                // 다시 시도할 수 있도록 요청 전 상태로 되돌린다
                if (previousCursor == null) {
                    mIsInitialPageLoading = false;
                } else {
                    mCursor = previousCursor;
                }
                mSavedStateHandle.set("messageFormState", new InputMessageFormState(throwable.getMessage()));
            }

            @Override
            public void onLoading() {
            }
        });
    }

    public static final class ScrollEvent {
        public final boolean initialLoad;

        public final int addedCount;

        public final int itemCount;

        public final boolean requestedMore;

        // 실시간으로 받은 새 메시지
        public final boolean received;

        public ScrollEvent(boolean initialLoad, int addedCount, int itemCount, boolean requestedMore, boolean received) {
            this.initialLoad = initialLoad;
            this.addedCount = addedCount;
            this.itemCount = itemCount;
            this.requestedMore = requestedMore;
            this.received = received;
        }
    }

    public static final class InputMessageFormState implements Parcelable {
        public String messageError;

        public InputMessageFormState(String messageError) {
            this.messageError = messageError;
        }

        protected InputMessageFormState(Parcel in) {
            messageError = in.readString();
        }

        public static final Creator<InputMessageFormState> CREATOR = new Creator<InputMessageFormState>() {
            @Override
            public InputMessageFormState createFromParcel(Parcel in) {
                return new InputMessageFormState(in);
            }

            @Override
            public InputMessageFormState[] newArray(int size) {
                return new InputMessageFormState[size];
            }
        };

        @Override
        public int describeContents() {
            return 0;
        }

        @Override
        public void writeToParcel(Parcel parcel, int i) {
            parcel.writeString(messageError);
        }
    }
}
