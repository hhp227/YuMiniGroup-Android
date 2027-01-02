package com.hhp227.yu_minigroup.activity;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.databinding.DataBindingUtil;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.adapter.ReplyListAdapter;
import com.hhp227.yu_minigroup.databinding.ActivityArticleBinding;
import com.hhp227.yu_minigroup.databinding.ArticleDetailBinding;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.PollItem;
import com.hhp227.yu_minigroup.dto.ReplyItem;
import com.hhp227.yu_minigroup.fragment.Tab1Fragment;
import com.hhp227.yu_minigroup.handler.OnActivityArticleEventListener;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.helper.ReportHelper;
import com.hhp227.yu_minigroup.ui.PollView;
import com.hhp227.yu_minigroup.viewmodel.ArticleViewModel;

import java.util.ArrayList;

public class ArticleActivity extends AppCompatActivity implements OnActivityArticleEventListener {
    private static final int UPDATE_ARTICLE = 10;

    private static final int UPDATE_REPLY = 20;

    private ReplyListAdapter mAdapter;

    private ActivityArticleBinding mActivityArticleBinding;

    private ArticleDetailBinding mArticleDetailBinding;

    private ArticleViewModel mViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mActivityArticleBinding = DataBindingUtil.setContentView(this, R.layout.activity_article);
        mArticleDetailBinding = ArticleDetailBinding.inflate(getLayoutInflater());
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(ArticleViewModel.class);
        mAdapter = new ReplyListAdapter();

        mActivityArticleBinding.setLifecycleOwner(this);
        mActivityArticleBinding.setViewModel(mViewModel);
        mActivityArticleBinding.setHandler(this);
        setAppBar(mActivityArticleBinding.toolbar);
        mArticleDetailBinding.setHandler(this);
        mArticleDetailBinding.pollView.setOnPollListener(new PollView.OnPollListener() {
            @Override
            public void onVote(Integer optionIndex) {
                mViewModel.vote(optionIndex);
            }

            @Override
            public void onVotersClick(int optionIndex) {
                mViewModel.fetchVoters(optionIndex);
            }
        });
        mActivityArticleBinding.lvArticle.addHeaderView(mArticleDetailBinding.getRoot());
        mActivityArticleBinding.lvArticle.setAdapter(mAdapter);
        registerForContextMenu(mActivityArticleBinding.lvArticle);
        observeViewModelData();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mActivityArticleBinding = null;
        mArticleDetailBinding = null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (mViewModel.mIsAuthorized) {
            menu.add(Menu.NONE, 1, Menu.NONE, "수정하기");
            menu.add(Menu.NONE, 2, Menu.NONE, "삭제하기");
        } else {
            menu.add(Menu.NONE, 3, Menu.NONE, "신고하기");
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        switch (id) {
            case android.R.id.home:
                finish();
                return true;
            case 1:
                Intent modifyIntent = new Intent(this, CreateArticleActivity.class);
                ArticleItem articleItem = mViewModel.getArticle().getValue();
                PollItem pollItem = mViewModel.getPoll().getValue();

                if (articleItem != null) {
                    modifyIntent.putExtra("grp_id", mViewModel.mGroupId);
                    modifyIntent.putExtra("sbjt", articleItem.getTitle());
                    modifyIntent.putExtra("txt", articleItem.getContent());
                    modifyIntent.putStringArrayListExtra("img", (ArrayList<String>) articleItem.getImages());
                    modifyIntent.putExtra("vid", articleItem.getYoutube());
                    modifyIntent.putExtra("poll", pollItem != null ? pollItem : articleItem.getPoll());
                    modifyIntent.putExtra("grp_key", mViewModel.mGroupKey);
                    modifyIntent.putExtra("artl_key", mViewModel.mArticleKey);
                    modifyIntent.putExtra("type", 1);
                    startActivityForResult(modifyIntent, UPDATE_ARTICLE);
                }
                return true;
            case 2:
                showDeleteConfirmDialog("게시글을 삭제하시겠습니까?", () -> mViewModel.deleteArticle());
                return true;
            case 3:
                ArticleItem reportedArticle = mViewModel.getArticle().getValue();

                ReportHelper.report(this, "게시글", "그룹: " + mViewModel.mGroupName + " (" + mViewModel.mGroupKey + ")\n"
                        + "게시글: " + mViewModel.mArticleKey + "\n"
                        + (reportedArticle != null ? "제목: " + reportedArticle.getTitle() + "\n작성자: " + reportedArticle.getName() + " (" + reportedArticle.getUid() + ")\n" : ""));
                return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == UPDATE_ARTICLE && resultCode == RESULT_OK) {
            mViewModel.refresh();
        } else if (requestCode == UPDATE_REPLY && resultCode == RESULT_OK && data != null) {
            mViewModel.refreshReply();
        }
    }

    /**
     * 댓글을 길게 클릭하면 콘텍스트 메뉴가 뜸
     */
    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        int position = ((AdapterView.AdapterContextMenuInfo) menuInfo).position;
        boolean auth = !mAdapter.getCurrentList().isEmpty() && position != 0 && mAdapter.getCurrentList().get(position - 1).getValue().getUid().equals(mViewModel.getUser().getUid());

        menu.setHeaderTitle("작업선택");
        menu.add(Menu.NONE, 1, Menu.NONE, "내용 복사");
        if (position != 0 && auth) {
            menu.add(Menu.NONE, 2, Menu.NONE, "댓글 수정");
            menu.add(Menu.NONE, 3, Menu.NONE, "댓글 삭제");
        } else if (position != 0) {
            menu.add(Menu.NONE, 4, Menu.NONE, "댓글 신고");
        }
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        String replyKey = mAdapter.getCurrentList().isEmpty() || info.position == 0 ? null : mAdapter.getCurrentList().get(info.position - 1).getKey();
        ReplyItem replyItem = mAdapter.getCurrentList().isEmpty() || info.position == 0 ? null : mAdapter.getCurrentList().get(info.position - 1).getValue(); // 헤더가 있기때문에 포지션에서 -1을 해준다.

        if (replyItem != null) {
            String replyId = replyItem.getId();

            switch (item.getItemId()) {
                case 1:
                    android.content.ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);

                    clipboard.setText(info.position == 0 ? mArticleDetailBinding.tvContent.getText().toString() : replyItem.getReply());
                    Toast.makeText(getApplicationContext(), "클립보드에 복사되었습니다!", Toast.LENGTH_SHORT).show();
                    return true;
                case 2:
                    Intent intent = new Intent(getBaseContext(), UpdateReplyActivity.class);
                    String reply = replyItem.getReply();

                    intent.putExtra("grp_id", mViewModel.mGroupId);
                    intent.putExtra("cmt", reply);
                    intent.putExtra("cmmt_num", replyId);
                    intent.putExtra("artl_key", mViewModel.mArticleKey);
                    intent.putExtra("cmmt_key", replyKey);
                    startActivityForResult(intent, UPDATE_REPLY);
                    return true;
                case 3:
                    showDeleteConfirmDialog("댓글을 삭제하시겠습니까?", () -> mViewModel.deleteReply(replyKey));
                    return true;
                case 4:
                    ReportHelper.report(this, "댓글", "그룹: " + mViewModel.mGroupName + " (" + mViewModel.mGroupKey + ")\n"
                            + "게시글: " + mViewModel.mArticleKey + "\n"
                            + "댓글: " + replyKey + "\n"
                            + "작성자: " + replyItem.getName() + " (" + replyItem.getUid() + ")\n"
                            + "내용: " + replyItem.getReply() + "\n");
                    return true;
            }
        }
        return false;
    }

    @Override
    public void onReplyFocusChange(boolean hasFocus) {
        if (hasFocus)
            mActivityArticleBinding.lvArticle.setTranscriptMode(ListView.TRANSCRIPT_MODE_NORMAL);
    }

    @Override
    public void onRefresh() {
        new Handler(getMainLooper()).postDelayed(() -> {
            mViewModel.refresh();
            mActivityArticleBinding.srlArticle.setRefreshing(false);
        }, 1000);
    }

    @Override
    public boolean onLongClick(View v) {
        v.showContextMenu();
        return true;
    }

    private void setAppBar(Toolbar toolbar) {
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null)
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }

    private void observeViewModelData() {
        mViewModel.isSuccess().observe(this, isSuccess -> {
            if (isSuccess) {
                setResult(RESULT_OK);
                finish();
            }
        });
        mViewModel.getMessage().observe(this, message -> {
            if (message != null && !message.isEmpty()) {
                Snackbar.make(mActivityArticleBinding.lvArticle, message, Snackbar.LENGTH_LONG).show();
            }
        });
        mViewModel.getReplyItemList().observe(this, replyItemList -> mAdapter.submitList(replyItemList));
        mViewModel.getReplyError().observe(this, message -> Toast.makeText(ArticleActivity.this, message, Toast.LENGTH_SHORT).show());
        mViewModel.getArticle().observe(this, articleItem -> {
            mArticleDetailBinding.setArticleItem(articleItem);
            mArticleDetailBinding.setCookie(mViewModel.getCookie());
            mArticleDetailBinding.setOnImageClickListener(position -> {
                Intent intent = new Intent(ArticleActivity.this, PictureActivity.class);

                intent.putStringArrayListExtra("images", (ArrayList<String>) articleItem.getImages());
                intent.putExtra("position", position);
                startActivity(intent);
            });
        });
        mViewModel.getPoll().observe(this, pollItem -> mArticleDetailBinding.pollView.setPoll(pollItem, mViewModel.getUser().getUid()));
        mViewModel.isVoteFailed().observe(this, isVoteFailed -> {
            if (isVoteFailed) {
                mArticleDetailBinding.pollView.reset();
            }
        });
        mViewModel.getVoters().observe(this, voters -> {
            if (voters != null) {
                mViewModel.clearVoters();
                new AlertDialog.Builder(this)
                        .setTitle(voters.getKey() + " (" + voters.getValue().size() + "명)")
                        .setItems(voters.getValue().toArray(new String[0]), null)
                        .setPositiveButton("확인", null)
                        .show();
            }
        });
        mViewModel.isArticleUpdated().observe(this, isUpdateArticle -> {
            if (isUpdateArticle) {
                ArticleItem articleItem = mViewModel.getArticle().getValue();

                if (articleItem != null) {
                    Intent intent = new Intent(getApplicationContext(), Tab1Fragment.class);
                    PollItem pollItem = mViewModel.getPoll().getValue();

                    intent.putExtra("position", mViewModel.mPosition);
                    intent.putExtra("sbjt", articleItem.getTitle());
                    intent.putExtra("txt", articleItem.getContent());
                    intent.putStringArrayListExtra("img", (ArrayList<String>) articleItem.getImages());
                    intent.putExtra("cmmt_cnt", articleItem.getReplyCount());
                    intent.putExtra("youtube", articleItem.getYoutube());
                    intent.putExtra("poll", pollItem != null ? pollItem : articleItem.getPoll());
                    setResult(RESULT_OK, intent);
                }
            }
        });
        mViewModel.getScrollToLastState().observe(this, isScrollToLast -> {
            if (isScrollToLast) {
                InputMethodManager inputMethodManager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);

                inputMethodManager.hideSoftInputFromWindow(mActivityArticleBinding.lvArticle.getWindowToken(), 0);
                setListViewBottom();
            }
        });
    }

    /**
     * 리스트뷰 하단으로 간다.
     */
    private void setListViewBottom() {
        new Handler(getMainLooper()).postDelayed(() -> {
            int articleHeight = mArticleDetailBinding.getRoot().getMeasuredHeight();

            mActivityArticleBinding.lvArticle.setSelection(articleHeight);
        }, 500);
    }

    private void showDeleteConfirmDialog(String message, Runnable onConfirm) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);

        builder.setMessage(message);
        builder.setPositiveButton("확인", (dialog, which) -> onConfirm.run());
        builder.setNegativeButton("취소", (dialog, which) -> dialog.dismiss());
        builder.show();
    }
}