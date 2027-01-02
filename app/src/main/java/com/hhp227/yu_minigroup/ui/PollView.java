package com.hhp227.yu_minigroup.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.dto.PollItem;

/**
 * 게시글 상세의 투표. 항목을 고르고 버튼을 눌러야 투표되며, 이미 투표한 항목을 고른 상태에서는 버튼이 투표 취소가 된다.
 */
public class PollView extends LinearLayout {
    private static final int GRAY = Color.parseColor("#a0a3a7");

    private PollItem mPollItem;

    private Integer mMyVote, mSelectedIndex;

    private OnPollListener mOnPollListener;

    public PollView(Context context) {
        this(context, null);
    }

    public PollView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        GradientDrawable background = new GradientDrawable();

        background.setColor(Color.WHITE);
        background.setCornerRadius(dp(4));
        background.setStroke(Math.max(1, dp(1) / 2), Color.LTGRAY);
        setBackground(background);
        setOrientation(VERTICAL);
        setPadding(dp(12), dp(12), dp(12), dp(12));
        setVisibility(GONE);
    }

    public void setOnPollListener(OnPollListener onPollListener) {
        this.mOnPollListener = onPollListener;
    }

    public void setPoll(@Nullable PollItem pollItem, String uid) {
        if (pollItem != null) {
            Integer myVote = pollItem.voteOf(uid);
            boolean isSamePoll = mPollItem != null && mPollItem.getCreatedAt() == pollItem.getCreatedAt();
            boolean isSameVote = myVote != null ? myVote.equals(mMyVote) : mMyVote == null;

            // 다른 사람의 투표로 갱신될 때는 아직 보내지 않은 내 선택을 지우지 않는다
            if (!isSamePoll || !isSameVote || (mSelectedIndex != null && mSelectedIndex >= pollItem.optionCount())) {
                mSelectedIndex = myVote;
            }
            mMyVote = myVote;
        } else {
            mMyVote = null;
            mSelectedIndex = null;
        }
        mPollItem = pollItem;

        render();
    }

    private void render() {
        removeAllViews();
        setVisibility(mPollItem != null ? VISIBLE : GONE);
        if (mPollItem != null) {
            int totalVoteCount = mPollItem.totalVoteCount();
            TextView questionView = createText(mPollItem.getQuestion(), 15, Color.BLACK);

            questionView.setTypeface(Typeface.DEFAULT_BOLD);
            addView(questionView);
            for (int i = 0; i < mPollItem.optionCount(); i++) {
                addView(createOptionView(i, totalVoteCount));
            }
            addView(createFooterView(totalVoteCount));
        }
    }

    private View createOptionView(int index, int totalVoteCount) {
        LinearLayout row = new LinearLayout(getContext());
        LinearLayout contentLayout = new LinearLayout(getContext());
        RadioButton radioButton = new RadioButton(getContext());
        ProgressBar progressBar = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
        int voteCount = mPollItem.voters(index).size();
        boolean isVotersVisible = !mPollItem.isAnonymous() && voteCount > 0;
        TextView countView = createText(voteCount + "명", 13, isVotersVisible ? Color.DKGRAY : GRAY);
        TypedValue selectableBackground = new TypedValue();

        radioButton.setChecked(mSelectedIndex != null && mSelectedIndex == index);
        radioButton.setClickable(false);
        radioButton.setFocusable(false);
        radioButton.setButtonTintList(ColorStateList.valueOf(primaryColor()));
        radioButton.jumpDrawablesToCurrentState(); // 다시 그릴 때마다 선택 애니메이션이 반복되지 않게 한다
        progressBar.setMax(Math.max(totalVoteCount, 1));
        progressBar.setProgress(voteCount);
        progressBar.setProgressTintList(ColorStateList.valueOf(primaryColor()));
        contentLayout.setOrientation(VERTICAL);
        contentLayout.addView(createText(mPollItem.getOptions().get(index), 14, Color.BLACK));
        contentLayout.addView(progressBar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(10)));
        countView.setGravity(Gravity.CENTER);
        countView.setMinWidth(dp(48));
        countView.setMinHeight(dp(44));
        // 공개 투표는 인원수를 누르면 투표한 사람을 보여준다
        if (isVotersVisible) {
            countView.setPaintFlags(countView.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            countView.setOnClickListener(v -> {
                if (mOnPollListener != null) {
                    mOnPollListener.onVotersClick(index);
                }
            });
        }
        getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, selectableBackground, true);
        row.setBackgroundResource(selectableBackground.resourceId);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        row.addView(radioButton);
        row.addView(contentLayout, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        row.addView(countView);
        row.setOnClickListener(v -> {
            mSelectedIndex = index;

            render();
        });
        return row;
    }

    private View createFooterView(int totalVoteCount) {
        LinearLayout footer = new LinearLayout(getContext());
        Button voteButton = new Button(getContext());
        boolean isVoted = mSelectedIndex != null && mSelectedIndex.equals(mMyVote);
        boolean isEnabled = mSelectedIndex != null;
        Integer requestIndex = isVoted ? null : mSelectedIndex;

        voteButton.setText(isVoted ? "투표 취소" : mMyVote != null ? "투표 변경" : "투표하기");
        voteButton.setTextColor(Color.WHITE);
        voteButton.setEnabled(isEnabled);
        voteButton.setBackgroundTintList(ColorStateList.valueOf(!isEnabled ? GRAY : isVoted ? Color.DKGRAY : primaryColor()));
        voteButton.setOnClickListener(v -> {
            v.setEnabled(false); // 결과가 오면 다시 그려지므로 그동안 두 번 눌리지 않게 한다
            if (mOnPollListener != null) {
                mOnPollListener.onVote(requestIndex);
            }
        });
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.addView(createText(totalVoteCount + "명 참여 · " + (mPollItem.isAnonymous() ? "익명 투표" : "공개 투표"), 13, GRAY), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        footer.addView(voteButton);
        return footer;
    }

    // 투표에 실패하면 갱신이 오지 않으므로 버튼을 다시 누를 수 있게 한다
    public void reset() {
        render();
    }

    private TextView createText(String text, int sizeSp, int color) {
        TextView textView = new TextView(getContext());

        textView.setText(text);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        textView.setTextColor(color);
        return textView;
    }

    private int primaryColor() {
        return ContextCompat.getColor(getContext(), R.color.colorPrimary);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    public interface OnPollListener {
        // optionIndex가 null이면 투표 취소
        void onVote(@Nullable Integer optionIndex);

        void onVotersClick(int optionIndex);
    }
}
