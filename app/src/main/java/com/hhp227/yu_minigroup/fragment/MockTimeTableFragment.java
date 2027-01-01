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

import com.hhp227.yu_minigroup.databinding.FragmentMockTimetableBinding;
import com.hhp227.yu_minigroup.databinding.TimetableInputDigBinding;
import com.hhp227.yu_minigroup.dto.TimetableItem;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.MockTimeTableViewModel;

public class MockTimeTableFragment extends Fragment {
    private MockTimeTableViewModel mViewModel;

    private FragmentMockTimetableBinding mBinding;

    public MockTimeTableFragment() {
    }

    public static MockTimeTableFragment newInstance() {
        return new MockTimeTableFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentMockTimetableBinding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(MockTimeTableViewModel.class);
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(getViewLifecycleOwner());
        mBinding.timetableView.setOnCellClickListener(id -> {
            TimetableItem timetableItem = mViewModel.getTimetableItem(id);

            if (timetableItem != null) {
                showUpdateTimetableDialog(timetableItem);
            } else {
                showAddTimetableDialog(id);
            }
        });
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

    /*데이터가 없는 곳을 클릭했을 때 띄어주는 다이얼로그*/
    private void showAddTimetableDialog(int id) {
        TimetableInputDigBinding binding = TimetableInputDigBinding.inflate(getLayoutInflater());

        new AlertDialog.Builder(requireContext())
                .setTitle("시간표")
                .setView(binding.getRoot())
                .setPositiveButton("저장", (dialog, which) -> mViewModel.addTimetable(id, binding.inputSubject.getText().toString(), binding.inputClassroom.getText().toString()))
                .setNegativeButton("취소", (dialog, which) -> dialog.cancel())
                .show();
    }

    /*클릭한 곳에 데이터가 있을 경우 띄어주는 수정가능한 다이얼로그*/
    private void showUpdateTimetableDialog(TimetableItem timetableItem) {
        TimetableInputDigBinding binding = TimetableInputDigBinding.inflate(getLayoutInflater());

        binding.inputSubject.setText(timetableItem.subject);
        binding.inputClassroom.setText(timetableItem.classroom);
        // 강의명, 강의실을 적는 창을 각각 클릭했을 때 출력된 데이터를 지워준다.
        binding.inputSubject.setOnClickListener(v -> binding.inputSubject.setText(null));
        binding.inputClassroom.setOnClickListener(v -> binding.inputClassroom.setText(null));
        new AlertDialog.Builder(requireContext())
                .setTitle("TimeTable")
                .setView(binding.getRoot())
                .setPositiveButton("수정", (dialog, which) -> mViewModel.updateTimetable(timetableItem.id, binding.inputSubject.getText().toString(), binding.inputClassroom.getText().toString()))
                .setNegativeButton("삭제", (dialog, which) -> mViewModel.deleteTimetable(timetableItem.id))
                .show();
    }
}
