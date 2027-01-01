package com.hhp227.yu_minigroup.activity;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.databinding.DataBindingUtil;
import androidx.lifecycle.ViewModelProvider;

import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.adapter.NotificationListAdapter;
import com.hhp227.yu_minigroup.databinding.ActivityNotificationBinding;
import com.hhp227.yu_minigroup.dto.NotificationItem;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.helper.NotificationHelper;
import com.hhp227.yu_minigroup.viewmodel.NotificationViewModel;

public class NotificationActivity extends AppCompatActivity {
    private ActivityNotificationBinding mBinding;

    private NotificationListAdapter mAdapter;

    private NotificationViewModel mViewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mBinding = DataBindingUtil.setContentView(this, R.layout.activity_notification);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(NotificationViewModel.class);
        mAdapter = new NotificationListAdapter();

        if (mViewModel.getUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(this);
        mBinding.rvNotification.setAdapter(mAdapter);
        setSupportActionBar(mBinding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        mAdapter.setOnItemClickListener(entry -> openNotification(entry.getKey(), entry.getValue()));
        observeViewModelData();
        if (savedInstanceState == null) {
            openPushedNotification(getIntent());
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openPushedNotification(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mBinding = null;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // 앱이 꺼진 상태에서 푸시로 들어왔다면 뒤에 화면이 없으므로 메인화면으로 돌아간다
    @Override
    public void finish() {
        if (isTaskRoot() && mViewModel.getUser() != null) {
            startActivity(new Intent(this, MainActivity.class));
        }
        super.finish();
    }

    private void observeViewModelData() {
        mViewModel.getItemList().observe(this, notificationItemList -> mAdapter.submitList(notificationItemList));
        mViewModel.getMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openPushedNotification(Intent intent) {
        String key = intent.getStringExtra("key");

        // 최근 앱 목록에서 다시 열면 예전 푸시의 내용이 그대로 전달된다
        if (key == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return;
        }
        NotificationItem notificationItem = new NotificationItem();

        notificationItem.setType(intent.getStringExtra("type"));
        notificationItem.setFromUserName(intent.getStringExtra("fromUserName"));
        notificationItem.setTargetId(intent.getStringExtra("targetId"));
        notificationItem.setGroupKey(intent.getStringExtra("groupKey"));
        notificationItem.setGroupName(intent.getStringExtra("groupName"));
        notificationItem.setGroupChat(Boolean.parseBoolean(intent.getStringExtra("groupChat")));
        openNotification(key, notificationItem);
    }

    private void openNotification(String key, NotificationItem notificationItem) {
        if (!notificationItem.isRead()) {
            mViewModel.markAsRead(key);
        }
        NotificationHelper.cancel(this, key);
        if (NotificationItem.TYPE_CHAT.equals(notificationItem.getType())) {
            Intent intent = new Intent(this, ChatActivity.class);

            intent.putExtra("grp_chat", notificationItem.isGroupChat());
            intent.putExtra("chat_nm", notificationItem.isGroupChat() ? notificationItem.getGroupName() : notificationItem.getFromUserName());
            intent.putExtra("uid", notificationItem.getTargetId());
            startActivity(intent);
        } else if (NotificationItem.TYPE_REPLY.equals(notificationItem.getType())) {
            Intent intent = new Intent(this, ArticleActivity.class);

            intent.putExtra("grp_nm", notificationItem.getGroupName());
            intent.putExtra("grp_key", notificationItem.getGroupKey());
            intent.putExtra("artl_key", notificationItem.getTargetId());
            intent.putExtra("position", 0);
            intent.putExtra("auth", true); // 댓글 알림은 게시글 작성자에게만 온다
            startActivity(intent);
        }
    }
}
