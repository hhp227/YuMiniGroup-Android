package com.hhp227.yu_minigroup.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.databinding.ChatRoomItemBinding;
import com.hhp227.yu_minigroup.dto.ChatRoomItem;

import java.util.ArrayList;
import java.util.List;

public class ChatRoomListAdapter extends RecyclerView.Adapter<ChatRoomListAdapter.ChatRoomListHolder> {
    private final List<ChatRoomItem> mChatRoomItemList = new ArrayList<>();

    private OnItemClickListener mOnItemClickListener;

    @NonNull
    @Override
    public ChatRoomListHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ChatRoomListHolder(ChatRoomItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ChatRoomListHolder holder, int position) {
        holder.bind(mChatRoomItemList.get(position));
    }

    @Override
    public int getItemCount() {
        return mChatRoomItemList.size();
    }

    public void setOnItemClickListener(OnItemClickListener onItemClickListener) {
        this.mOnItemClickListener = onItemClickListener;
    }

    public void submitList(List<ChatRoomItem> chatRoomItemList) {
        mChatRoomItemList.clear();
        mChatRoomItemList.addAll(chatRoomItemList);
        notifyDataSetChanged();
    }

    public class ChatRoomListHolder extends RecyclerView.ViewHolder {
        private final ChatRoomItemBinding mBinding;

        ChatRoomListHolder(ChatRoomItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;

            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();

                if (mOnItemClickListener != null && position != RecyclerView.NO_POSITION) {
                    mOnItemClickListener.onItemClick(mChatRoomItemList.get(position));
                }
            });
        }

        private void bind(ChatRoomItem chatRoomItem) {
            mBinding.setChatRoomItem(chatRoomItem);
            mBinding.executePendingBindings();
        }
    }

    public interface OnItemClickListener {
        void onItemClick(ChatRoomItem chatRoomItem);
    }
}
