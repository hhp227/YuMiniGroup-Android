package com.hhp227.yu_minigroup.activity;

import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.adapter.MessageListAdapter;
import com.hhp227.yu_minigroup.databinding.ActivityChatBinding;
import com.hhp227.yu_minigroup.dto.MessageItem;
import com.hhp227.yu_minigroup.helper.NotificationHelper;
import com.hhp227.yu_minigroup.helper.ReportHelper;
import com.hhp227.yu_minigroup.viewmodel.ChatViewModel;

import java.util.ArrayList;
import java.util.List;

public class ChatActivity extends AppCompatActivity {
    private static final int JUMP_TO_BOTTOM_ITEM_THRESHOLD = 4;

    private static final int SMOOTH_SCROLL_ITEM_COUNT = 20;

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
        mAdapter = new MessageListAdapter(new ArrayList<MessageItem>(), mViewModel.getUser().getUid());

        setContentView(mBinding.getRoot());
        setSupportActionBar(mBinding.toolbar);
        if (getSupportActionBar() != null) {
            boolean isGroupChat = getIntent().getBooleanExtra("grp_chat", false);

            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(getIntent().getStringExtra("chat_nm") + (isGroupChat ? " 그룹채팅방" : ""));
        }
        subscribeUi();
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
        mBinding.setLifecycleOwner(this);
        mBinding.rvMessage.setAdapter(mAdapter);
        mBinding.tvJumpToBottom.setOnClickListener(view -> jumpToBottom());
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
    private void jumpToBottom() {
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
