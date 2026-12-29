package com.hhp227.yu_minigroup.adapter;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.databinding.EmojiItemBinding;

public class EmojiListAdapter extends RecyclerView.Adapter<EmojiListAdapter.EmojiHolder> {
    private static final String[] EMOJIS = {
            "😀", "😁", "😂", "😃", "😄", "😅", "😆", "😉",
            "😊", "😋", "😎", "😍", "😘", "😗", "😙", "😚",
            "☺️", "🙂", "🤗", "😇", "🤓", "🤔", "😐", "😑",
            "😶", "🙄", "😏", "😣", "😥", "😮", "🤐", "😯",
            "😪", "😫", "😴", "😌", "😛", "😜", "😝", "😒",
            "😓", "😔", "😕", "🙃", "🤑", "😲", "😷", "🤒",
            "🤕", "☹️", "🙁", "😖", "😞", "😟", "😤", "😢",
            "😭", "😦", "😧", "😨", "😩", "😬", "😰", "😱",
            "😳", "😵", "😡", "😠", "😈", "👿", "👹", "👺",
            "💀", "👻", "👽", "🤖", "💩", "😺", "😸", "😹",
            "😻", "😼", "😽", "🙀", "😿", "😾", "👦", "👧",
            "👨", "👩", "👴", "👵", "👶", "👱", "👮", "👲",
            "👳", "👷", "⛑️", "👸", "💂", "🕵", "🎅", "👰",
            "👼", "💆", "💇", "🙍", "🙎", "🙅", "🙆", "💁",
            "🙋", "🙇", "🙌", "🙏", "🗣", "👤", "👥", "🚶",
            "🏃", "👯", "💃", "🕴", "👫", "👬", "👭", "💏"
    };

    private final OnItemClickListener mOnItemClickListener;

    public EmojiListAdapter(OnItemClickListener onItemClickListener) {
        this.mOnItemClickListener = onItemClickListener;
    }

    @NonNull
    @Override
    public EmojiHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new EmojiHolder(EmojiItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull EmojiHolder holder, int position) {
        String emoji = EMOJIS[position];

        holder.mBinding.setEmoji(emoji);
        holder.mBinding.getRoot().setOnClickListener(view -> mOnItemClickListener.onItemClick(emoji));
        holder.mBinding.executePendingBindings();
    }

    @Override
    public int getItemCount() {
        return EMOJIS.length;
    }

    public interface OnItemClickListener {
        void onItemClick(String emoji);
    }

    public static class EmojiHolder extends RecyclerView.ViewHolder {
        private final EmojiItemBinding mBinding;

        public EmojiHolder(EmojiItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }
    }
}
