package com.hhp227.yu_minigroup.fragment;

import android.os.Bundle;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.lifecycle.ViewModelProvider;
import com.hhp227.yu_minigroup.adapter.MemberListAdapter;
import com.hhp227.yu_minigroup.databinding.FragmentMemberBinding;
import com.hhp227.yu_minigroup.dto.MemberItem;
import com.hhp227.yu_minigroup.handler.OnFragmentMemberManagementEventListener;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.MemberManagementViewModel;

import java.util.ArrayList;

public class MemberManagementFragment extends Fragment implements OnFragmentMemberManagementEventListener {
    private static final String GROUP_ID = "grp_id";

    private static final String GROUP_KEY = "key";

    private MemberListAdapter mAdapter;

    private FragmentMemberBinding mBinding;

    private MemberManagementViewModel mViewModel;

    public MemberManagementFragment() {
    }

    public static MemberManagementFragment newInstance(String grpId, String key) {
        MemberManagementFragment fragment = new MemberManagementFragment();
        Bundle args = new Bundle();

        args.putString(GROUP_ID, grpId);
        args.putString(GROUP_KEY, key);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentMemberBinding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(MemberManagementViewModel.class);
        mAdapter = new MemberListAdapter(new ArrayList<>());
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(getViewLifecycleOwner());
        mBinding.setHandler(this);
        mBinding.lvMember.setAdapter(mAdapter);
        mBinding.lvMember.setOnItemClickListener((parent, v, position, id) -> {
            MemberItem memberItem = (MemberItem) parent.getItemAtPosition(position);

            if (memberItem.pending) {
                showJoinRequestDialog(memberItem);
            }
        });
        observeViewModelData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding = null;
    }

    @Override
    public void onRefresh() {
        mViewModel.refresh();
    }

    private void showJoinRequestDialog(MemberItem memberItem) {
        new AlertDialog.Builder(requireContext())
                .setTitle("가입 신청")
                .setMessage(memberItem.name + "님의 가입 신청을 승인하시겠습니까?")
                .setPositiveButton("승인", (dialog, which) -> mViewModel.approve(memberItem))
                .setNegativeButton("거절", (dialog, which) -> mViewModel.reject(memberItem))
                .setNeutralButton("취소", null)
                .show();
    }

    private void observeViewModelData() {
        mViewModel.isLoading().observe(getViewLifecycleOwner(), isLoading -> mBinding.srlMember.setRefreshing(Boolean.TRUE.equals(isLoading)));
        mViewModel.getItemList().observe(getViewLifecycleOwner(), memberItemList -> mAdapter.submitList(memberItemList));
        mViewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        });
    }
}

