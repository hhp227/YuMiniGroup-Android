package com.hhp227.yu_minigroup.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.databinding.MessageItemLeftBinding;
import com.hhp227.yu_minigroup.databinding.MessageItemRightBinding;
import com.hhp227.yu_minigroup.dto.MessageItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MessageListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int MSG_TYPE_LEFT = 0;

    private static final int MSG_TYPE_RIGHT = 1;

    private final List<MessageItem> mMessageItems;

    // 화면에 마지막으로 반영한 값. MessageItem은 값이 제자리에서 바뀌므로 따로 남겨 두어야 비교할 수 있다
    private List<List<Object>> mContents;

    private final String mUid;

    private final OnAttachmentClickListener mOnAttachmentClickListener;

    public MessageListAdapter(List<MessageItem> messageItems, String uid, OnAttachmentClickListener onAttachmentClickListener) {
        this.mMessageItems = messageItems;
        this.mContents = getContents(messageItems);
        this.mUid = uid;
        this.mOnAttachmentClickListener = onAttachmentClickListener;
    }

    // 바뀐 부분만 알려야 지난 메시지를 앞에 추가해도 RecyclerView가 보고 있던 위치를 유지한다
    public void submitList(List<MessageItem> messageItems) {
        List<MessageItem> oldItems = new ArrayList<>(mMessageItems);
        List<MessageItem> newItems = messageItems != null ? new ArrayList<>(messageItems) : new ArrayList<>();
        List<List<Object>> oldContents = mContents;
        List<List<Object>> newContents = getContents(newItems);
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldItems.size();
            }

            @Override
            public int getNewListSize() {
                return newItems.size();
            }

            // 전송 중이던 메시지는 보낸 뒤에야 key가 생기므로 같은 객체인지도 확인한다
            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                MessageItem oldItem = oldItems.get(oldItemPosition);
                MessageItem newItem = newItems.get(newItemPosition);
                return oldItem == newItem || (oldItem.getKey() != null && oldItem.getKey().equals(newItem.getKey()));
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                return oldContents.get(oldItemPosition).equals(newContents.get(newItemPosition));
            }
        }, false);

        mMessageItems.clear();
        mMessageItems.addAll(newItems);
        mContents = newContents;
        diffResult.dispatchUpdatesTo(this);
    }

    /*날짜, 이름, 시간 표시는 앞뒤 메시지에 따라 달라지므로 이웃한 메시지의 값도 함께 담는다*/
    private static List<List<Object>> getContents(List<MessageItem> messageItems) {
        List<List<Object>> contents = new ArrayList<>(messageItems.size());

        for (int i = 0; i < messageItems.size(); i++) {
            MessageItem messageItem = messageItems.get(i);
            MessageItem previousItem = i > 0 ? messageItems.get(i - 1) : null;
            MessageItem nextItem = i + 1 < messageItems.size() ? messageItems.get(i + 1) : null;

            contents.add(Arrays.asList(
                    messageItem.getFrom(), messageItem.getName(), messageItem.getTimestamp(),
                    messageItem.getDisplayMessage(), messageItem.getDisplayImage(), messageItem.getImage(),
                    messageItem.getFileUrl(), messageItem.getFileName(), messageItem.getFileSize(),
                    messageItem.isSending(), messageItem.isFailed(), messageItem.getUnreadCount(),
                    previousItem != null ? previousItem.getFrom() : null, previousItem != null ? previousItem.getTimestamp() : null,
                    nextItem != null ? nextItem.getFrom() : null, nextItem != null ? nextItem.getTimestamp() : null));
        }
        return contents;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == MSG_TYPE_LEFT) {
            return new MessageListLeftHolder(MessageItemLeftBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        } else if (viewType == MSG_TYPE_RIGHT) {
            return new MessageListRightHolder(MessageItemRightBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        throw new NullPointerException();
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof MessageListLeftHolder) {
            ((MessageListLeftHolder) holder).bind(mMessageItems.get(position));
        } else if (holder instanceof MessageListRightHolder) {
            ((MessageListRightHolder) holder).bind(mMessageItems.get(position));
        }
    }

    @Override
    public int getItemCount() {
        return mMessageItems.size();
    }

    @Override
    public int getItemViewType(int position) {
        return !mMessageItems.get(position).getFrom().equals(mUid) ? MSG_TYPE_LEFT : MSG_TYPE_RIGHT;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    private static String getTimeStamp(long time) {
        return new SimpleDateFormat("a h:mm", Locale.getDefault()).format(time);
    }

    /*그날의 첫 메시지이면 날짜를, 아니면 null을 반환*/
    private String getDateText(int position) {
        String date = getDate(mMessageItems.get(position).getTimestamp());
        return position == 0 || !date.equals(getDate(mMessageItems.get(position - 1).getTimestamp())) ? date : null;
    }

    private static String getDate(long time) {
        return new SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(time);
    }

    /*이전 메시지와 같은 시간, 같은 사람의 메시지로 묶이지 않으면 true(이름, 프로필 이미지 표시)*/
    private boolean isSeparated(int position, MessageItem messageItem) {
        return !(getDateText(position) == null
                && getTimeStamp(mMessageItems.get(position - 1).getTimestamp()).equals(getTimeStamp(messageItem.getTimestamp()))
                && mMessageItems.get(position - 1).getFrom().equals(messageItem.getFrom()));
    }

    /*다음 메시지와 같은 시간, 같은 사람의 메시지면 마지막 메시지에만 시간을 표시*/
    private boolean isTimestampVisible(int position, MessageItem messageItem) {
        return position + 1 == mMessageItems.size()
                || getDateText(position + 1) != null
                || !getTimeStamp(messageItem.getTimestamp()).equals(getTimeStamp(mMessageItems.get(position + 1).getTimestamp()))
                || !messageItem.getFrom().equals(mMessageItems.get(position + 1).getFrom());
    }

    /*아직 올리지 못한 이미지와 파일은 열 수 없다*/
    private void bindAttachmentClick(View imageView, View fileView, MessageItem messageItem) {
        imageView.setOnClickListener(view -> mOnAttachmentClickListener.onImageClick(messageItem));
        imageView.setClickable(messageItem.getImage() != null);
        fileView.setOnClickListener(view -> mOnAttachmentClickListener.onFileClick(messageItem));
        fileView.setClickable(messageItem.getFileUrl() != null);
    }

    public interface OnAttachmentClickListener {
        void onImageClick(MessageItem messageItem);

        void onFileClick(MessageItem messageItem);
    }

    public class MessageListLeftHolder extends RecyclerView.ViewHolder {
        private final MessageItemLeftBinding mBinding;

        public MessageListLeftHolder(MessageItemLeftBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind(MessageItem messageItem) {
            mBinding.setMessageItem(messageItem);
            mBinding.setDateText(getDateText(getAdapterPosition()));
            mBinding.setTimeStamp(getTimeStamp(messageItem.getTimestamp()));
            mBinding.setSeparated(isSeparated(getAdapterPosition(), messageItem));
            mBinding.setTimestampVisible(isTimestampVisible(getAdapterPosition(), messageItem));
            mBinding.setCookie(AppController.getInstance().getCookieManager().getCookie(EndPoint.LOGIN));
            bindAttachmentClick(mBinding.ivImage, mBinding.messageFile.getRoot(), messageItem);
            mBinding.executePendingBindings();
        }
    }

    public class MessageListRightHolder extends RecyclerView.ViewHolder {
        private final MessageItemRightBinding mBinding;

        public MessageListRightHolder(MessageItemRightBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind(MessageItem messageItem) {
            mBinding.setMessageItem(messageItem);
            mBinding.setDateText(getDateText(getAdapterPosition()));
            mBinding.setTimeStamp(getTimeStamp(messageItem.getTimestamp()));
            mBinding.setSeparated(isSeparated(getAdapterPosition(), messageItem));
            mBinding.setTimestampVisible(isTimestampVisible(getAdapterPosition(), messageItem));
            mBinding.setCookie(AppController.getInstance().getCookieManager().getCookie(EndPoint.LOGIN));
            bindAttachmentClick(mBinding.ivImage, mBinding.messageFile.getRoot(), messageItem);
            mBinding.executePendingBindings();
        }
    }
}
