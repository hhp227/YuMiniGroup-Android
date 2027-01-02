package com.hhp227.yu_minigroup.ui;

import android.content.Context;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.hhp227.yu_minigroup.databinding.DialogPollBinding;
import com.hhp227.yu_minigroup.dto.PollItem;

import java.util.ArrayList;
import java.util.List;

/**
 * 작성 화면에서 투표를 새로 만들거나, 아직 아무도 투표하지 않은 투표를 고치는 창.
 */
public final class PollEditDialog {
    private static final int MAX_OPTION_LENGTH = 50;

    private final Context mContext;

    private final DialogPollBinding mBinding;

    private PollEditDialog(Context context) {
        mContext = context;
        mBinding = DialogPollBinding.inflate(LayoutInflater.from(context));
    }

    public static AlertDialog show(Context context, @Nullable PollItem pollItem, OnPollEditListener listener) {
        return new PollEditDialog(context).create(pollItem, listener);
    }

    private AlertDialog create(@Nullable PollItem pollItem, OnPollEditListener listener) {
        if (pollItem != null) {
            mBinding.etQuestion.setText(pollItem.getQuestion());
            mBinding.cbAnonymous.setChecked(pollItem.isAnonymous());
            for (int i = 0; i < pollItem.optionCount(); i++) {
                addOption(pollItem.getOptions().get(i));
            }
        }
        while (mBinding.llOptions.getChildCount() < PollItem.MIN_OPTION_COUNT) {
            addOption("");
        }
        mBinding.btnAddOption.setOnClickListener(v -> addOption("").requestFocus());
        AlertDialog dialog = new AlertDialog.Builder(mContext)
                .setTitle(pollItem != null ? "투표 수정" : "투표 첨부")
                .setView(mBinding.getRoot())
                .setPositiveButton("확인", null)
                .setNegativeButton("취소", null)
                .create();

        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        // 입력이 잘못되면 창을 닫지 않아야 하므로 버튼 동작을 직접 건다
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String question = mBinding.etQuestion.getText().toString().trim();
            List<String> options = getOptions();
            String error = validate(question, options);

            if (error == null) {
                listener.onPollEdited(new PollItem(question, options, mBinding.cbAnonymous.isChecked(), pollItem != null ? pollItem.getCreatedAt() : System.currentTimeMillis()));
                dialog.dismiss();
            } else {
                Toast.makeText(mContext, error, Toast.LENGTH_SHORT).show();
            }
        });
        return dialog;
    }

    private EditText addOption(String text) {
        LinearLayout row = new LinearLayout(mContext);
        EditText editText = new EditText(mContext);
        ImageButton removeButton = new ImageButton(mContext);

        editText.setHint("항목 입력");
        editText.setSingleLine(true);
        editText.setFilters(new InputFilter[] {new InputFilter.LengthFilter(MAX_OPTION_LENGTH)});
        editText.setText(text);
        removeButton.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        removeButton.setBackground(null);
        removeButton.setContentDescription("항목 삭제");
        removeButton.setOnClickListener(v -> {
            if (mBinding.llOptions.getChildCount() > PollItem.MIN_OPTION_COUNT) {
                mBinding.llOptions.removeView(row);
                updateAddButton();
            } else {
                editText.setText("");
            }
        });
        row.addView(editText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(removeButton);
        mBinding.llOptions.addView(row);
        updateAddButton();
        return editText;
    }

    private void updateAddButton() {
        mBinding.btnAddOption.setEnabled(mBinding.llOptions.getChildCount() < PollItem.MAX_OPTION_COUNT);
    }

    // 비워 둔 칸은 항목으로 치지 않는다
    private List<String> getOptions() {
        List<String> options = new ArrayList<>();

        for (int i = 0; i < mBinding.llOptions.getChildCount(); i++) {
            EditText editText = (EditText) ((ViewGroup) mBinding.llOptions.getChildAt(i)).getChildAt(0);
            String option = editText.getText().toString().trim();

            if (!option.isEmpty()) {
                options.add(option);
            }
        }
        return options;
    }

    private static String validate(String question, List<String> options) {
        if (question.isEmpty()) {
            return "투표 제목을 입력하세요.";
        } else if (options.size() < PollItem.MIN_OPTION_COUNT) {
            return "항목을 " + PollItem.MIN_OPTION_COUNT + "개 이상 입력하세요.";
        }
        for (int i = 0; i < options.size(); i++) {
            if (options.indexOf(options.get(i)) != i) {
                return "같은 항목이 있습니다.";
            }
        }
        return null;
    }

    public interface OnPollEditListener {
        void onPollEdited(PollItem pollItem);
    }
}
