package com.hhp227.yu_minigroup.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.databinding.NotificationItemBinding;
import com.hhp227.yu_minigroup.dto.NotificationItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class NotificationListAdapter extends RecyclerView.Adapter<NotificationListAdapter.NotificationListHolder> {
    private final List<Map.Entry<String, NotificationItem>> mNotificationItemList = new ArrayList<>();

    private OnItemClickListener mOnItemClickListener;

    @NonNull
    @Override
    public NotificationListHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new NotificationListHolder(NotificationItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationListHolder holder, int position) {
        holder.bind(mNotificationItemList.get(position).getValue());
    }

    @Override
    public int getItemCount() {
        return mNotificationItemList.size();
    }

    public void setOnItemClickListener(OnItemClickListener onItemClickListener) {
        this.mOnItemClickListener = onItemClickListener;
    }

    public void submitList(List<Map.Entry<String, NotificationItem>> notificationItemList) {
        mNotificationItemList.clear();
        mNotificationItemList.addAll(notificationItemList);
        notifyDataSetChanged();
    }

    public class NotificationListHolder extends RecyclerView.ViewHolder {
        private final NotificationItemBinding mBinding;

        NotificationListHolder(NotificationItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;

            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();

                if (mOnItemClickListener != null && position != RecyclerView.NO_POSITION) {
                    mOnItemClickListener.onItemClick(mNotificationItemList.get(position));
                }
            });
        }

        private void bind(NotificationItem notificationItem) {
            mBinding.setNotificationItem(notificationItem);
            mBinding.executePendingBindings();
        }
    }

    public interface OnItemClickListener {
        void onItemClick(Map.Entry<String, NotificationItem> entry);
    }
}
