package com.hhp227.yu_minigroup.adapter;

import android.view.LayoutInflater;
import android.view.Menu;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.recyclerview.widget.RecyclerView;
import com.hhp227.yu_minigroup.databinding.WriteContentBinding;
import com.hhp227.yu_minigroup.databinding.WriteTextBinding;

import java.util.List;
import java.util.Map;

public class WriteListAdapter extends RecyclerView.Adapter {
    public static final int GROUP_EDIT_POLL = 4; // 작성 화면의 메뉴 그룹 번호. 0~3은 이미 쓰고 있다

    private static final int TYPE_TEXT = 0;

    private static final int TYPE_CONTENT = 1;

    private final List<Object> mWriteItemList;

    public WriteListAdapter(List<Object> writeItemList) {
        this.mWriteItemList = writeItemList;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        switch (viewType) {
            case TYPE_TEXT:
                return new HeaderHolder(WriteTextBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_CONTENT:
                return new ItemHolder(WriteContentBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        throw new RuntimeException();
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).bind((Map<String, MutableLiveData<String>>) mWriteItemList.get(position));
        } else if (holder instanceof ItemHolder) {
            ((ItemHolder) holder).bind(mWriteItemList.get(position));
        }
    }

    @Override
    public int getItemCount() {
        return mWriteItemList.size();
    }

    @Override
    public int getItemViewType(int position) {
        return position < 1 ? TYPE_TEXT : TYPE_CONTENT;
    }

    public Map<String, MutableLiveData<String>> getHeaderItem() {
        return (Map<String, MutableLiveData<String>>) mWriteItemList.get(0);
    }

    public List<Object> getItemList() {
        return mWriteItemList;
    }

    public void submitList(List<Object> contentList) {
        mWriteItemList.clear();
        mWriteItemList.addAll(contentList);
        notifyDataSetChanged();
    }

    public static class HeaderHolder extends RecyclerView.ViewHolder {
        private final WriteTextBinding mBinding;

        public HeaderHolder(WriteTextBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind(Map<String, MutableLiveData<String>> headerItem) {
            mBinding.setItem(headerItem);
            mBinding.executePendingBindings();
        }
    }

    public class ItemHolder extends RecyclerView.ViewHolder {
        private final WriteContentBinding mBinding;

        public ItemHolder(WriteContentBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;

            mBinding.ivImagePreview.setOnClickListener(view -> {
                view.setOnCreateContextMenuListener((menu, v, menuInfo) -> {
                    menu.setHeaderTitle("작업 선택");
                    menu.add(0, getAdapterPosition(), Menu.NONE, "삭제");
                });
                view.showContextMenu();
            });
            mBinding.tvPollPreview.setOnClickListener(view -> {
                view.setOnCreateContextMenuListener((menu, v, menuInfo) -> {
                    menu.setHeaderTitle("작업 선택");
                    menu.add(0, getAdapterPosition(), Menu.NONE, "삭제");
                    menu.add(GROUP_EDIT_POLL, Menu.NONE, Menu.NONE, "수정");
                });
                view.showContextMenu();
            });
        }

        public void bind(Object object) {
            mBinding.setContent(object);
            mBinding.executePendingBindings();
        }
    }
}
