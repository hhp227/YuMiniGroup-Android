package com.hhp227.yu_minigroup.activity;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.format.Formatter;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.adapter.EmojiListAdapter;
import com.hhp227.yu_minigroup.adapter.LocalImageListAdapter;
import com.hhp227.yu_minigroup.adapter.MessageListAdapter;
import com.hhp227.yu_minigroup.databinding.ActivityChatBinding;
import com.hhp227.yu_minigroup.dto.LocalFile;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.handler.OnActivityChatEventListener;
import com.hhp227.yu_minigroup.helper.NotificationHelper;
import com.hhp227.yu_minigroup.helper.ReportHelper;
import com.hhp227.yu_minigroup.viewmodel.ChatViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChatActivity extends AppCompatActivity implements OnActivityChatEventListener, MessageListAdapter.OnAttachmentClickListener {
    private static final int JUMP_TO_BOTTOM_ITEM_THRESHOLD = 4;

    private static final int SMOOTH_SCROLL_ITEM_COUNT = 20;

    private static final int LOCAL_IMAGE_SPAN_COUNT = 3;

    private static final int EMOJI_SPAN_COUNT = 8;

    private static final int KEYBOARD_HIDE_TIMEOUT = 400;

    private static final String FILE_HOST = "firebasestorage.googleapis.com";

    private final ActivityResultLauncher<String[]> mPermissionLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> onImagePermissionResult());

    private final ActivityResultLauncher<String[]> mFileLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
        if (uri != null) {
            onFileSelected(uri);
        }
    });

    private final OnBackPressedCallback mOnBackPressedCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            mViewModel.hideSelector();
        }
    };

    private final Runnable mShowSelector = this::showSelector;

    // 마지막으로 뜬 키보드 높이. 아직 뜬 적이 없으면 0이고, 이때는 레이아웃에 정한 높이를 쓴다
    private int mKeyboardHeight;

    // 키보드가 내려가면 열 선택 칸. 없으면 null
    private ChatViewModel.InputSelector mPendingSelector;

    private LocalImageListAdapter mLocalImageListAdapter;

    private boolean mHasSelection;

    private boolean mIsJumpToBottomVisible;

    private MessageListAdapter mAdapter;

    private View.OnLayoutChangeListener mOnLayoutChangeListener;

    private ActivityChatBinding mBinding;

    private ChatViewModel mViewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mBinding = ActivityChatBinding.inflate(getLayoutInflater());
        mViewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        mAdapter = new MessageListAdapter(new ArrayList<MessageItem>(), mViewModel.getUser().getUid(), this);

        setContentView(mBinding.getRoot());
        setSupportActionBar(mBinding.toolbar);
        if (getSupportActionBar() != null) {
            boolean isGroupChat = getIntent().getBooleanExtra("grp_chat", false);

            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getIntent().getStringExtra("chat_nm") + (isGroupChat ? " 그룹채팅방" : ""));
        }
        subscribeUi();
        setupSelector();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // 처음 불러오기에 실패했다면 화면에 돌아올 때 다시 시도한다
        mViewModel.fetchInitialPage();
        mViewModel.keepNotificationAsRead();
        mViewModel.resumeReading();
        NotificationHelper.enterChatRoom(this, getIntent().getStringExtra("uid"));
    }

    @Override
    protected void onStop() {
        super.onStop();
        mViewModel.removeNotificationObserver();
        mViewModel.pauseReading();
        NotificationHelper.leaveChatRoom(getIntent().getStringExtra("uid"));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mBinding.getRoot().removeCallbacks(mShowSelector);
        if (mOnLayoutChangeListener != null) {
            mBinding.rvMessage.removeOnLayoutChangeListener(mOnLayoutChangeListener);
        }
        mBinding.rvMessage.clearOnScrollListeners();
        mOnLayoutChangeListener = null;
        mBinding = null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(Menu.NONE, 1, Menu.NONE, "신고하기");
        // 그룹 채팅방은 그룹을 탈퇴하면 목록에서 빠지므로 1:1 채팅방에만 둔다
        if (!getIntent().getBooleanExtra("grp_chat", false)) {
            menu.add(Menu.NONE, 2, Menu.NONE, "채팅방 나가기");
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 1) {
            boolean isGroupChat = getIntent().getBooleanExtra("grp_chat", false);

            ReportHelper.report(this, "채팅방", (isGroupChat ? "그룹 채팅방: " : "1:1 채팅 상대: ") + getIntent().getStringExtra("chat_nm") + " (" + getIntent().getStringExtra("uid") + ")\n"
                    + "신고자: " + mViewModel.getUser().getUid() + "\n"
                    + "문제가 된 메시지의 내용과 보낸 시각을 사유에 함께 적어 주세요.\n");
            return true;
        } else if (item.getItemId() == 2) {
            showLeaveDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showLeaveDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);

        builder.setTitle("채팅방 나가기");
        builder.setMessage("채팅방을 나가면 내 대화 내용이 모두 삭제되고 되돌릴 수 없습니다. 상대방의 대화 내용은 그대로 남습니다.");
        builder.setPositiveButton("나가기", (dialog, which) -> mViewModel.leaveChatRoom());
        builder.setNegativeButton("취소", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void subscribeUi() {
        mBinding.setViewModel(mViewModel);
        mBinding.setHandler(this);
        mBinding.setLifecycleOwner(this);
        mBinding.rvMessage.setAdapter(mAdapter);
        mOnLayoutChangeListener = (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom < oldBottom && mHasSelection && mAdapter.getItemCount() > 0) {
                mBinding.rvMessage.post(() -> mBinding.rvMessage.scrollToPosition(mAdapter.getItemCount() - 1));
            }
        };
        mBinding.rvMessage.addOnLayoutChangeListener(mOnLayoutChangeListener);
        mBinding.rvMessage.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                super.onScrollStateChanged(recyclerView, newState);
                if (!mBinding.rvMessage.canScrollVertically(-1) && !mViewModel.hasRequestedMore()) {
                    mViewModel.fetchPreviousPage();
                }
            }

            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();

                if (layoutManager != null) {
                    mHasSelection = layoutManager.findFirstCompletelyVisibleItemPosition() + layoutManager.getChildCount() > layoutManager.getItemCount() - 2;
                    updateJumpToBottomButton(layoutManager.findLastVisibleItemPosition(), layoutManager.getItemCount(),
                            recyclerView.computeVerticalScrollRange() - recyclerView.computeVerticalScrollOffset() - recyclerView.computeVerticalScrollExtent());
                }
            }
        });
        mViewModel.getMessageItemList().observe(this, new Observer<List<MessageItem>>() {
            @Override
            public void onChanged(List<MessageItem> messageItems) {
                mAdapter.submitList(messageItems);
            }
        });
        mViewModel.getScrollEvent().observe(this, new Observer<ChatViewModel.ScrollEvent>() {
            @Override
            public void onChanged(ChatViewModel.ScrollEvent scrollEvent) {
                if (scrollEvent != null && scrollEvent.received) {
                    // 지난 메시지를 읽는 중(버튼이 떠 있을 때)이면 읽던 위치를 유지한다
                    if (!mIsJumpToBottomVisible) {
                        mBinding.rvMessage.scrollToPosition(scrollEvent.itemCount - 1);
                    }
                    return;
                }
                if (scrollEvent == null || (!scrollEvent.initialLoad && !mHasSelection && !scrollEvent.requestedMore)) {
                    return;
                }
                try {
                    if (scrollEvent.initialLoad) {
                        mBinding.rvMessage.scrollToPosition(scrollEvent.itemCount - 1);
                    } else {
                        LinearLayoutManager layoutManager = (LinearLayoutManager) mBinding.rvMessage.getLayoutManager();

                        if (layoutManager != null) {
                            layoutManager.scrollToPositionWithOffset(scrollEvent.addedCount, 10);
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        });
        mViewModel.isLeft().observe(this, new Observer<Boolean>() {
            @Override
            public void onChanged(Boolean isLeft) {
                if (isLeft) {
                    finish();
                }
            }
        });
        mViewModel.getMessageFormState().observe(this, new Observer<ChatViewModel.InputMessageFormState>() {
            @Override
            public void onChanged(ChatViewModel.InputMessageFormState inputMessageFormState) {
                if (inputMessageFormState != null && inputMessageFormState.messageError != null) {
                    Toast.makeText(ChatActivity.this, inputMessageFormState.messageError, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void setupSelector() {
        GridLayoutManager layoutManager = new GridLayoutManager(this, LOCAL_IMAGE_SPAN_COUNT);
        mLocalImageListAdapter = new LocalImageListAdapter(LOCAL_IMAGE_SPAN_COUNT, this::selectImage);

        mBinding.rvLocalImage.setLayoutManager(layoutManager);
        mBinding.rvLocalImage.setAdapter(mLocalImageListAdapter);
        mBinding.rvLocalImage.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 0 && layoutManager.findLastVisibleItemPosition() == mLocalImageListAdapter.getItemCount() - 1) {
                    mViewModel.fetchMoreLocalImages();
                }
            }
        });
        mBinding.rvEmoji.setLayoutManager(new GridLayoutManager(this, EMOJI_SPAN_COUNT));
        mBinding.rvEmoji.setAdapter(new EmojiListAdapter(this::insertEmoji));
        // 키보드가 뜨고 질 때마다 화면이 다시 배치되므로 이때 높이를 기억한다
        mBinding.getRoot().addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int keyboardHeight = getVisibleKeyboardHeight();

            if (keyboardHeight > 0) {
                mKeyboardHeight = keyboardHeight;
            } else if (mPendingSelector != null) {
                view.removeCallbacks(mShowSelector);
                view.post(mShowSelector);
            }
        });
        getOnBackPressedDispatcher().addCallback(this, mOnBackPressedCallback);
        mViewModel.getLocalImageList().observe(this, mLocalImageListAdapter::submitList);
        mViewModel.getSelectedImage().observe(this, mLocalImageListAdapter::setSelectedImage);
        mViewModel.getSelectedFile().observe(this, file -> {
            if (file != null) {
                showSendFileDialog(file);
            }
        });
        mViewModel.getInputSelector().observe(this, inputSelector -> {
            boolean isVisible = inputSelector != ChatViewModel.InputSelector.NONE;

            mOnBackPressedCallback.setEnabled(isVisible);
            if (isVisible && !mIsJumpToBottomVisible) {
                scrollToLastMessage();
            }
        });
    }

    @Override
    public void onSelectEmojiClick() {
        openSelector(ChatViewModel.InputSelector.EMOJI);
    }

    @Override
    public void onInputClick() {
        mViewModel.hideSelector();
    }

    @Override
    public void onInputFocusChange(boolean hasFocus) {
        if (hasFocus) {
            mViewModel.hideSelector();
        }
    }

    @Override
    public void onSelectImageClick() {
        // 일부 사진만 허용한 상태면 다시 요청해야 보여줄 사진을 더 고를 수 있다
        if (hasImagePermission() && !isPartialImagePermission()) {
            openSelector(ChatViewModel.InputSelector.IMAGE);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mPermissionLauncher.launch(new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED});
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            mPermissionLauncher.launch(new String[]{Manifest.permission.READ_MEDIA_IMAGES});
        } else {
            mPermissionLauncher.launch(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE});
        }
    }

    // 일부 사진만 허용한 경우도 쓸 수 있으므로 요청 결과 대신 현재 권한을 확인한다
    private void onImagePermissionResult() {
        if (hasImagePermission()) {
            openSelector(ChatViewModel.InputSelector.IMAGE);
        } else {
            mViewModel.hideSelector();
            Toast.makeText(this, R.string.chat_photo_permission_denied, Toast.LENGTH_SHORT).show();
        }
    }

    private boolean hasImagePermission() {
        return isGranted(Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ? Manifest.permission.READ_MEDIA_IMAGES : Manifest.permission.READ_EXTERNAL_STORAGE)
                || isPartialImagePermission();
    }

    private boolean isPartialImagePermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                && isGranted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                && !isGranted(Manifest.permission.READ_MEDIA_IMAGES);
    }

    private boolean isGranted(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    // 키보드가 떠 있으면 내려간 다음에 그 자리에 연다
    private void openSelector(ChatViewModel.InputSelector inputSelector) {
        InputMethodManager inputMethodManager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        boolean isKeyboardVisible = getVisibleKeyboardHeight() > 0;

        inputMethodManager.hideSoftInputFromWindow(mBinding.etInputMsg.getWindowToken(), 0);
        mBinding.etInputMsg.clearFocus();
        mPendingSelector = inputSelector;
        mBinding.getRoot().removeCallbacks(mShowSelector);
        mBinding.getRoot().postDelayed(mShowSelector, isKeyboardVisible ? KEYBOARD_HIDE_TIMEOUT : 0);
    }

    private void showSelector() {
        if (mKeyboardHeight > 0) {
            setHeight(mBinding.rvEmoji, mKeyboardHeight);
            setHeight(mBinding.rvLocalImage, mKeyboardHeight);
        }
        mViewModel.showSelector(mPendingSelector);
        mPendingSelector = null;
    }

    private void setHeight(View view, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();

        params.height = height;
        view.setLayoutParams(params);
    }

    // 입력창의 커서 자리에 넣는다. 선택한 글이 있으면 바꾼다
    private void insertEmoji(String emoji) {
        Editable text = mBinding.etInputMsg.getText();
        int start = Math.max(0, mBinding.etInputMsg.getSelectionStart());
        int end = Math.max(0, mBinding.etInputMsg.getSelectionEnd());

        text.replace(Math.min(start, end), Math.max(start, end), emoji);
    }

    @Override
    public void onAttachFileClick() {
        mViewModel.hideSelector();
        try {
            mFileLauncher.launch(new String[]{"*/*"});
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.chat_file_open_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void onFileSelected(Uri uri) {
        mViewModel.selectFile(uri);
    }

    private void showSendFileDialog(LocalFile file) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_attach_file)
                .setMessage(getString(R.string.chat_file_send_message, file.getName(), Formatter.formatShortFileSize(this, file.getSize())))
                .setPositiveButton("전송", (dialog, which) -> {
                    mViewModel.clearSelectedFile();
                    mViewModel.sendFile(file);
                })
                .setNegativeButton("취소", (dialog, which) -> mViewModel.clearSelectedFile())
                .setOnCancelListener(dialog -> mViewModel.clearSelectedFile())
                .show();
    }

    @Override
    public void onFileClick(MessageItem messageItem) {
        new AlertDialog.Builder(this)
                .setTitle("파일 받기")
                .setMessage(getString(R.string.chat_file_open_message, messageItem.getFileName(), Formatter.formatShortFileSize(this, messageItem.getFileSize())))
                .setPositiveButton("받기", (dialog, which) -> openFile(Uri.parse(messageItem.getFileUrl())))
                .setNegativeButton("취소", null)
                .show();
    }

    // 메시지에 적힌 주소는 상대가 쓴 값이므로 우리가 올린 저장소 주소일 때만 연다
    private void openFile(Uri uri) {
        if ("https".equals(uri.getScheme()) && FILE_HOST.equals(uri.getHost())) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.chat_file_open_failed, Toast.LENGTH_SHORT).show();
            }
        } else {
            Toast.makeText(this, R.string.chat_file_open_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private int getVisibleKeyboardHeight() {
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(getWindow().getDecorView());
        return windowInsets == null ? 0 : windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom
                - windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
    }

    private void selectImage(Uri image) {
        Uri selectedImage = mViewModel.getSelectedImage().getValue();

        if (selectedImage != null && !selectedImage.equals(image)) {
            new AlertDialog.Builder(this)
                    .setTitle("안내")
                    .setMessage(R.string.chat_select_one_image)
                    .setPositiveButton("확인", null)
                    .show();
        } else {
            mViewModel.toggleImage(image);
        }
    }

    @Override
    public void onImageClick(MessageItem messageItem) {
        Intent intent = new Intent(this, PictureActivity.class);

        intent.putStringArrayListExtra("images", new ArrayList<>(Collections.singletonList(messageItem.getImage())));
        intent.putExtra("position", 0);
        startActivity(intent);
    }

    // 선택 칸이 열려 목록이 줄어든 다음에 맞춘다
    private void scrollToLastMessage() {
        mBinding.rvMessage.post(() -> {
            if (mBinding != null && mAdapter.getItemCount() > 0) {
                mBinding.rvMessage.scrollToPosition(mAdapter.getItemCount() - 1);
            }
        });
    }

    // 최신 메시지에서 멀어졌을 때만 버튼을 보인다 — 아래에 메시지가 5개 이상 남았거나 화면 높이보다 더 올라간 경우
    private void updateJumpToBottomButton(int lastVisibleItem, int itemCount, int remainingHeight) {
        if (mBinding != null) {
            int itemsBelow = itemCount - 1 - lastVisibleItem;
            boolean isVisible = lastVisibleItem >= 0 && itemsBelow > 0
                    && (itemsBelow > JUMP_TO_BOTTOM_ITEM_THRESHOLD || remainingHeight > mBinding.rvMessage.getHeight());

            if (mIsJumpToBottomVisible != isVisible) {
                mIsJumpToBottomVisible = isVisible;
                View button = mBinding.tvJumpToBottom;
                float hiddenOffset = 32 * getResources().getDisplayMetrics().density;

                button.animate().cancel();
                if (isVisible) {
                    if (button.getVisibility() != View.VISIBLE) {
                        button.setAlpha(0f);
                        button.setTranslationY(hiddenOffset);
                        button.setVisibility(View.VISIBLE);
                    }
                    button.animate().alpha(1f).translationY(0f);
                } else {
                    button.animate().alpha(0f).translationY(hiddenOffset).withEndAction(() -> button.setVisibility(View.INVISIBLE));
                }
            }
        }
    }

    // 멀리 있으면 마지막 근처까지 먼저 건너뛴 뒤 부드럽게 내려간다
    @Override
    public void onJumpToBottomClick() {
        LinearLayoutManager layoutManager = (LinearLayoutManager) mBinding.rvMessage.getLayoutManager();
        int lastPosition = mAdapter.getItemCount() - 1;

        if (layoutManager == null || lastPosition < 0) {
            return;
        }
        if (lastPosition - layoutManager.findLastVisibleItemPosition() > SMOOTH_SCROLL_ITEM_COUNT) {
            mBinding.rvMessage.scrollToPosition(lastPosition - SMOOTH_SCROLL_ITEM_COUNT);
        }
        mBinding.rvMessage.post(() -> {
            if (mBinding != null) {
                mBinding.rvMessage.smoothScrollToPosition(lastPosition);
            }
        });
    }
}
