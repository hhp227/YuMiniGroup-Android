package com.hhp227.yu_minigroup.fragment;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.activity.ChatActivity;
import com.hhp227.yu_minigroup.activity.MainActivity;
import com.hhp227.yu_minigroup.adapter.ChatRoomListAdapter;
import com.hhp227.yu_minigroup.databinding.FragmentChatListBinding;
import com.hhp227.yu_minigroup.dto.ChatRoomItem;
import com.hhp227.yu_minigroup.handler.OnFragmentListEventListener;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.ChatListViewModel;

public class ChatListFragment extends Fragment implements OnFragmentListEventListener {
    private ChatRoomListAdapter mAdapter;

    private FragmentChatListBinding mBinding;

    private ChatListViewModel mViewModel;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentChatListBinding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(ChatListViewModel.class);
        mAdapter = new ChatRoomListAdapter();
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(getViewLifecycleOwner());
        mBinding.setHandler(this);
        ((MainActivity) requireActivity()).setAppBar(mBinding.toolbar, getString(R.string.chat_list));
        mBinding.recyclerView.setAdapter(mAdapter);
        mAdapter.setOnItemClickListener(this::openChatRoom);
        observeViewModelData();
    }

    // 화면이 보이는 동안에는 새 메시지가 오면 목록이 바로 갱신된다
    @Override
    public void onStart() {
        super.onStart();
        mViewModel.fetchChatRoomList();
        mViewModel.observeChatRoomList();
    }

    @Override
    public void onStop() {
        super.onStop();
        mViewModel.removeChatRoomListObserver();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding = null;
    }

    @Override
    public void onRefresh() {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            // 기다리는 사이 다른 메뉴로 옮기면 화면이 이미 없다
            if (mBinding != null) {
                mViewModel.fetchChatRoomList();
                mBinding.srl.setRefreshing(false);
            }
        }, 1000);
    }

    private void openChatRoom(ChatRoomItem chatRoomItem) {
        Intent intent = new Intent(getContext(), ChatActivity.class);

        intent.putExtra("grp_chat", chatRoomItem.isGroupChat());
        intent.putExtra("chat_nm", chatRoomItem.getName());
        intent.putExtra("uid", chatRoomItem.getReceiver());
        startActivity(intent);
    }

    private void observeViewModelData() {
        mViewModel.getItemList().observe(getViewLifecycleOwner(), chatRoomItemList -> mAdapter.submitList(chatRoomItemList));
        mViewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Snackbar.make(mBinding.recyclerView, message, Snackbar.LENGTH_LONG).show();
            }
        });
    }
}
