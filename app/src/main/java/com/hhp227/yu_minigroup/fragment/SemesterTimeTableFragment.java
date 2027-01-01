package com.hhp227.yu_minigroup.fragment;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.hhp227.yu_minigroup.databinding.FragmentTimetableBinding;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.SemesterTimeTableViewModel;

public class SemesterTimeTableFragment extends Fragment {
    private SemesterTimeTableViewModel mViewModel;

    private FragmentTimetableBinding mBinding;

    public SemesterTimeTableFragment() {
    }

    public static SemesterTimeTableFragment newInstance() {
        return new SemesterTimeTableFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentTimetableBinding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(SemesterTimeTableViewModel.class);
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(getViewLifecycleOwner());
        mBinding.semesterTimetableView.setOnCellClickListener(this::showCellTextDialog);
        observeViewModelData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding = null;
    }

    private void observeViewModelData() {
        mViewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        });
    }

    /*셀에 다 보이지 않는 내용을 전부 보여주는 다이얼로그*/
    private void showCellTextDialog(String text) {
        new AlertDialog.Builder(requireContext())
                .setMessage(text)
                .setNegativeButton("닫기", (dialog, which) -> dialog.dismiss())
                .show();
    }
}
