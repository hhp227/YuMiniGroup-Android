package com.hhp227.yu_minigroup.viewmodel;

import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.data.ChatRepository;
import com.hhp227.yu_minigroup.data.FileRepository;
import com.hhp227.yu_minigroup.data.ImageRepository;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.dto.LocalFile;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.dto.ReadStatus;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.NotificationHelper;
import com.hhp227.yu_minigroup.helper.PreferenceManager;
import com.hhp227.yu_minigroup.helper.StorageCleaner;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ChatViewModel extends ViewModel {
    private static final int LIMIT = 50;

    private static final int LOCAL_IMAGE_LIMIT = 120;

    public final MutableLiveData<String> inputMessage;

    private final MutableLiveData<List<MessageItem>> mMessageItemList = new MutableLiveData<>(Collections.emptyList());

    private final List<MessageItem> mMessageItems = new ArrayList<>();

    private final MutableLiveData<ScrollEvent> mScrollEvent = new MutableLiveData<>();

    private final MutableLiveData<Boolean> mIsLeft = new MutableLiveData<>(false);

    private final MutableLiveData<List<Uri>> mLocalImageList = new MutableLiveData<>(Collections.emptyList());

    // 한 번에 한 장만 보낼 수 있다
    private final MutableLiveData<Uri> mSelectedImage = new MutableLiveData<>();

    // 골랐지만 아직 보낼지 확인하지 않은 파일
    private final MutableLiveData<LocalFile> mSelectedFile = new MutableLiveData<>();

    private final MutableLiveData<InputSelector> mInputSelector = new MutableLiveData<>(InputSelector.NONE);

    private final MutableLiveData<Boolean> mSending = new MutableLiveData<>(false);

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final ChatRepository mChatRepository;

    private final ImageRepository mImageRepository;

    private final FileRepository mFileRepository;

    private final NotificationRepository mNotificationRepository;

    private final SavedStateHandle mSavedStateHandle;

    private String mReceiver;

    private boolean mIsGroupChat;

    private String mCursor;

    private boolean mHasRequestedMore;

    // 실시간 수신, 내가 보낸 메시지, 페이지 조회에서 같은 메시지가 겹치지 않도록 거른다
    private final Set<String> mMessageKeys = new HashSet<>();

    // 업로드 중이거나 업로드에 실패한 이미지, 파일 메시지. 목록의 맨 아래에 보여준다
    private MessageItem mPendingItem;

    private boolean mIsLocalImageLoading;

    private boolean mIsLocalImageEndReached;

    private boolean mIsInitialPageLoading;

    private boolean mIsInitialPageLoaded;

    private boolean mIsCleared;

    // 읽음 기록을 받지 못하면 null이고, 이때는 안 읽은 사람 수를 표시하지 않는다
    private ReadStatus mReadStatus;

    // 채팅방이 화면에 보이는 동안에만 읽은 것으로 처리한다
    private boolean mIsReading;

    private String mLastReadKey;

    public ChatViewModel(
            SavedStateHandle savedStateHandle,
            ChatRepository chatRepository,
            ImageRepository imageRepository,
            FileRepository fileRepository,
            NotificationRepository notificationRepository
    ) {
        mChatRepository = chatRepository;
        mImageRepository = imageRepository;
        mFileRepository = fileRepository;
        mNotificationRepository = notificationRepository;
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

    public LiveData<List<Uri>> getLocalImageList() {
        return mLocalImageList;
    }

    public LiveData<Uri> getSelectedImage() {
        return mSelectedImage;
    }

    public LiveData<LocalFile> getSelectedFile() {
        return mSelectedFile;
    }

    public LiveData<InputSelector> getInputSelector() {
        return mInputSelector;
    }

    public LiveData<Boolean> getSending() {
        return mSending;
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

    // 사진은 열 때마다 새로 읽어 방금 찍은 사진도 보이게 한다
    public void showSelector(InputSelector inputSelector) {
        mInputSelector.setValue(inputSelector);
        if (inputSelector == InputSelector.IMAGE) {
            fetchLocalImageList(0);
        }
    }

    public void hideSelector() {
        mInputSelector.setValue(InputSelector.NONE);
    }

    public void fetchMoreLocalImages() {
        if (!mIsLocalImageEndReached) {
            fetchLocalImageList(mLocalImageList.getValue().size());
        }
    }

    // 이미 선택한 사진이면 선택을 푼다
    public void toggleImage(Uri image) {
        mSelectedImage.setValue(image.equals(mSelectedImage.getValue()) ? null : image);
    }

    public void actionSend() {
        String message = inputMessage.getValue() != null ? inputMessage.getValue().trim() : "";
        Uri image = mSelectedImage.getValue();

        if (!mSending.getValue()) {
            hideSelector();
            if (message.isEmpty() && image == null) {
                mSavedStateHandle.set("messageFormState", new InputMessageFormState("메시지를 입력하세요."));
            } else if (mReceiver == null) {
                mSavedStateHandle.set("messageFormState", new InputMessageFormState("채팅 대상 정보가 없습니다."));
            } else {
                inputMessage.setValue("");
                if (image != null) {
                    mSelectedImage.setValue(null);
                    sendImage(message, image);
                } else {
                    String key = mChatRepository.sendMessage(getUser(), mReceiver, mIsGroupChat, message);

                    // 전송에 실패해 남겨 둔 메시지는 다음 메시지를 보낼 때 치운다
                    mPendingItem = null;
                    addSentMessage(key, createMessageItem(message, "text"));
                }
            }
        }
    }

    public void selectFile(Uri uri) {
        mFileRepository.getFile(uri, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mSelectedFile.setValue((LocalFile) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                mSavedStateHandle.set("messageFormState", new InputMessageFormState(throwable instanceof IOException ? throwable.getMessage() : "파일을 읽을 수 없습니다."));
            }

            @Override
            public void onLoading() {
            }
        });
    }

    public void clearSelectedFile() {
        mSelectedFile.setValue(null);
    }

    public void sendFile(LocalFile file) {
        if (mSending.getValue()) {
            mSavedStateHandle.set("messageFormState", new InputMessageFormState("전송 중입니다. 잠시 후 다시 시도해 주세요."));
        } else if (mReceiver == null) {
            mSavedStateHandle.set("messageFormState", new InputMessageFormState("채팅 대상 정보가 없습니다."));
        } else {
            MessageItem messageItem = createMessageItem(MessageItem.toFileMessage(file.getName()), "file");

            messageItem.setFileName(file.getName());
            messageItem.setFileSize(file.getSize());
            addPendingItem(messageItem);
            mChatRepository.addChatFile(getUser().getUid(), file, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    sendFileMessage(messageItem, file, (String) data);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    onSendFailure(messageItem, "");
                }

                @Override
                public void onLoading() {
                }
            });
        }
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

    private void fetchLocalImageList(int offset) {
        if (!mIsLocalImageLoading) {
            mIsLocalImageLoading = true;
            mImageRepository.getImageList(offset, LOCAL_IMAGE_LIMIT, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    List<Uri> imageList = offset > 0 ? new ArrayList<>(mLocalImageList.getValue()) : new ArrayList<>();

                    imageList.addAll((List<Uri>) data);
                    mIsLocalImageLoading = false;
                    mIsLocalImageEndReached = ((List<Uri>) data).size() < LOCAL_IMAGE_LIMIT;
                    mLocalImageList.setValue(imageList);
                }

                @Override
                public void onFailure(Throwable throwable) {
                    mIsLocalImageLoading = false;
                    mSavedStateHandle.set("messageFormState", new InputMessageFormState("사진을 불러오지 못했습니다."));
                }

                @Override
                public void onLoading() {
                }
            });
        }
    }

    private void sendImage(String text, Uri image) {
        MessageItem messageItem = createMessageItem(MessageItem.toImageMessage(text), "image");

        messageItem.setLocalImage(image.toString());
        addPendingItem(messageItem);
        mImageRepository.compressImage(image, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                uploadImage(messageItem, text, (byte[]) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                onSendFailure(messageItem, text);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void addPendingItem(MessageItem messageItem) {
        messageItem.setSending(true);
        mPendingItem = messageItem;
        mSending.setValue(true);
        updateMessageItemList();
        mScrollEvent.setValue(new ScrollEvent(true, 0, mMessageItems.size() + 1, false, false));
    }

    private void uploadImage(MessageItem messageItem, String text, byte[] imageData) {
        mChatRepository.addChatImage(getUser().getUid(), imageData, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                sendImageMessage(messageItem, text, (String) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                onSendFailure(messageItem, text);
            }

            @Override
            public void onLoading() {
            }
        });
    }

    private void sendImageMessage(MessageItem messageItem, String text, String imageUrl) {
        String key = mChatRepository.sendImageMessage(getUser(), mReceiver, mIsGroupChat, messageItem.getMessage(), imageUrl, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
            }

            @Override
            public void onFailure(Throwable throwable) {
                StorageCleaner.delete(imageUrl);
                onSendFailure(messageItem, text);
            }

            @Override
            public void onLoading() {
            }
        });

        messageItem.setImage(imageUrl);
        onSendRequested(key, messageItem, text);
    }

    private void sendFileMessage(MessageItem messageItem, LocalFile file, String fileUrl) {
        String key = mChatRepository.sendFileMessage(getUser(), mReceiver, mIsGroupChat, messageItem.getMessage(), file, fileUrl, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
            }

            @Override
            public void onFailure(Throwable throwable) {
                StorageCleaner.delete(fileUrl);
                onSendFailure(messageItem, "");
            }

            @Override
            public void onLoading() {
            }
        });

        messageItem.setFileUrl(fileUrl);
        onSendRequested(key, messageItem, "");
    }

    // 업로드가 끝나 메시지를 보냈으면 전송 중이던 항목을 보낸 메시지로 바꾼다
    private void onSendRequested(String key, MessageItem messageItem, String text) {
        if (key != null) {
            messageItem.setSending(false);
            messageItem.setTimestamp(System.currentTimeMillis());
            mPendingItem = null;
            mSending.setValue(false);
            addSentMessage(key, messageItem);
        } else {
            onSendFailure(messageItem, text);
        }
    }

    // 실패한 메시지는 표시를 바꿔 남겨 두고, 그사이 새로 쓴 글이 없으면 입력했던 글을 되돌린다
    private void onSendFailure(MessageItem messageItem, String text) {
        messageItem.setSending(false);
        messageItem.setFailed(true);
        // 이미 보낸 뒤에 서버가 거절한 것이면 그사이 새로 보내는 메시지가 있을 수 있다
        if (messageItem == mPendingItem) {
            mSending.setValue(false);
        }
        if (TextUtils.isEmpty(inputMessage.getValue())) {
            inputMessage.setValue(text);
        }
        updateMessageItemList();
        mSavedStateHandle.set("messageFormState", new InputMessageFormState(messageItem.isFile() ? "파일을 보내지 못했습니다." : "이미지를 보내지 못했습니다."));
    }

    private MessageItem createMessageItem(String message, String type) {
        User user = getUser();

        return new MessageItem(user.getUid(), user.getName(), message, type, false, System.currentTimeMillis());
    }

    private void addSentMessage(String key, MessageItem messageItem) {
        if (key != null) {
            messageItem.setKey(key);
            if (mMessageKeys.add(key)) {
                mMessageItems.add(messageItem);
            } else {
                // 실시간 수신이 먼저 추가했으면 기기의 사진을 가진 쪽으로 바꾼다
                for (int i = mMessageItems.size() - 1; i >= 0; i--) {
                    if (key.equals(mMessageItems.get(i).getKey())) {
                        mMessageItems.set(i, messageItem);
                    }
                }
            }
            updateMessageItemList();
            mScrollEvent.setValue(new ScrollEvent(true, 0, mMessageItems.size(), false, false));
        }
    }

    private void updateMessageItemList() {
        updateUnreadCount();
        publishMessageItemList();
        markAsRead();
    }

    private void publishMessageItemList() {
        List<MessageItem> messageItemList = new ArrayList<>(mMessageItems);

        if (mPendingItem != null) {
            messageItemList.add(mPendingItem);
        }
        mMessageItemList.setValue(messageItemList);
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
                    publishMessageItemList();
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
                mScrollEvent.setValue(new ScrollEvent(false, 1, mMessageItemList.getValue().size(), false, true));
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
                // 지난 메시지가 더 없으면 커서를 비워 두어 스크롤할 때마다 다시 조회하지 않게 한다
                if (newCursor != null && (previousCursor == null || addedCount > 0)) {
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

    // 키보드 자리에 펼치는 선택 칸
    public enum InputSelector {
        NONE, EMOJI, IMAGE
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
