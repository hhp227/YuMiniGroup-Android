package com.hhp227.yu_minigroup.adapter;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.databinding.LocalImageItemBinding;

import java.util.ArrayList;
import java.util.List;

public class LocalImageListAdapter extends RecyclerView.Adapter<LocalImageListAdapter.LocalImageHolder> {
    private final List<Uri> mImageList = new ArrayList<>();

    private final int mSpanCount;

    private final OnItemClickListener mOnItemClickListener;

    private Uri mSelectedImage;

    public LocalImageListAdapter(int spanCount, OnItemClickListener onItemClickListener) {
        this.mSpanCount = spanCount;
        this.mOnItemClickListener = onItemClickListener;
    }

    public void submitList(List<Uri> imageList) {
        mImageList.clear();
        mImageList.addAll(imageList);
        notifyDataSetChanged();
    }

    public void setSelectedImage(Uri selectedImage) {
        int previousPosition = mImageList.indexOf(mSelectedImage);
        int position = mImageList.indexOf(selectedImage);

        mSelectedImage = selectedImage;
        if (previousPosition >= 0) {
            notifyItemChanged(previousPosition);
        }
        if (position >= 0) {
            notifyItemChanged(position);
        }
    }

    @NonNull
    @Override
    public LocalImageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LocalImageItemBinding binding = LocalImageItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);

        // 칸 너비와 같은 높이로 맞춰 정사각형으로 보이게 한다
        binding.getRoot().getLayoutParams().height = (parent.getWidth() - parent.getPaddingStart() - parent.getPaddingEnd()) / mSpanCount;
        return new LocalImageHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull LocalImageHolder holder, int position) {
        Uri image = mImageList.get(position);

        holder.mBinding.setImage(image);
        holder.mBinding.setSelected(image.equals(mSelectedImage));
        holder.mBinding.getRoot().setOnClickListener(view -> mOnItemClickListener.onItemClick(image));
        holder.mBinding.executePendingBindings();
    }

    @Override
    public int getItemCount() {
        return mImageList.size();
    }

    public interface OnItemClickListener {
        void onItemClick(Uri image);
    }

    public static class LocalImageHolder extends RecyclerView.ViewHolder {
        private final LocalImageItemBinding mBinding;

        public LocalImageHolder(LocalImageItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }
    }
}
