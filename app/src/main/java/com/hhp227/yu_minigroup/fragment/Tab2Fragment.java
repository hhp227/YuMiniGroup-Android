package com.hhp227.yu_minigroup.fragment;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearSmoothScroller;
import androidx.recyclerview.widget.RecyclerView;

import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.databinding.FragmentTab2Binding;
import com.hhp227.yu_minigroup.databinding.HeaderCalendarBinding;
import com.hhp227.yu_minigroup.databinding.ScheduleItemBinding;
import com.hhp227.yu_minigroup.handler.OnFragmentTabScrollListener;
import com.hhp227.yu_minigroup.helper.DateUtil;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.Tab2ViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Tab2Fragment extends Fragment implements OnFragmentTabScrollListener {
    private CalendarAdapter mAdapter;

    private FragmentTab2Binding mBinding;

    private Tab2ViewModel mViewModel;

    public static Tab2Fragment newInstance(boolean isAdmin, String key) {
        Tab2Fragment fragment = new Tab2Fragment();
        Bundle args = new Bundle();

        args.putBoolean("admin", isAdmin);
        args.putString("key", key);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentTab2Binding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(Tab2ViewModel.class);
        mAdapter = new CalendarAdapter();
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.rvCal.setAdapter(mAdapter);
        observeViewModelData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding = null;
    }

    @Override
    public boolean isScrolledToTop() {
        return mBinding == null || !mBinding.rvCal.canScrollVertically(-1);
    }

    private void observeViewModelData() {
        mViewModel.getCalendar().observe(getViewLifecycleOwner(), calendar -> mViewModel.fetchDataTask(calendar));
        // 화면을 다시 만들 때는 목록이 비어 있어 스크롤되지 않도록 itemList보다 먼저 관찰한다
        mViewModel.getSelectedDate().observe(getViewLifecycleOwner(), date -> scrollToSchedule(mAdapter.findPosition(date)));
        mViewModel.getItemList().observe(getViewLifecycleOwner(), itemList -> {
            if (!itemList.isEmpty()) {
                mAdapter.submitList(itemList);
            }
        });
        mViewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    public void onCreateScheduleActivityResult(ActivityResult result) {
        if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
            mViewModel.selectMonth(result.getData().getStringExtra("start_date"));
        }
    }

    // 일정이 화면에 보이지 않을 때만, 달력이 최대한 남도록 보일 만큼만 스크롤한다
    private void scrollToSchedule(int position) {
        RecyclerView.LayoutManager layoutManager = mBinding.rvCal.getLayoutManager();

        if (position != RecyclerView.NO_POSITION && layoutManager != null) {
            int margin = getResources().getDimensionPixelSize(R.dimen.schedule_scroll_margin);
            View itemView = layoutManager.findViewByPosition(position);
            Rect visibleRect = new Rect();

            // 상단 헤더가 펼쳐져 있으면 목록의 아래쪽은 화면 밖에 있다
            mBinding.getRoot().getGlobalVisibleRect(visibleRect);
            if (itemView == null || itemView.getTop() < 0 || itemView.getBottom() + margin > visibleRect.height()) {
                LinearSmoothScroller smoothScroller = new LinearSmoothScroller(requireContext()) {
                    @Override
                    public int calculateDtToFit(int viewStart, int viewEnd, int boxStart, int boxEnd, int snapPreference) {
                        return super.calculateDtToFit(viewStart, viewEnd + margin, boxStart, boxEnd, snapPreference);
                    }
                };

                smoothScroller.setTargetPosition(position);
                ((TabHostLayoutFragment) requireParentFragment()).appbarLayoutCollapse();
                layoutManager.startSmoothScroll(smoothScroller);
            }
        }
    }

    private void showRemoveDialog(Map<String, String> item) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());

        builder.setMessage("일정을 삭제하시겠습니까?");
        builder.setPositiveButton("예", (dialog, which) -> mViewModel.removeSchedule(item));
        builder.setNegativeButton("아니오", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    public static class HeaderHolder extends RecyclerView.ViewHolder {
        public HeaderHolder(HeaderCalendarBinding binding) {
            super(binding.getRoot());
        }
    }

    public static class ItemHolder extends RecyclerView.ViewHolder {
        private final ScheduleItemBinding mBinding;

        public ItemHolder(ScheduleItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind(Map<String, String> map) {
            mBinding.setItem(map);
            mBinding.executePendingBindings();
        }
    }

    private class CalendarAdapter extends RecyclerView.Adapter {
        private static final int TYPE_CALENDAR = 0;

        private static final int TYPE_ITEM = 1;

        private final List<Map<String, String>> mCurrentList = new ArrayList<>();

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (viewType == TYPE_CALENDAR) {
                HeaderCalendarBinding binding = HeaderCalendarBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);

                binding.setViewModel(mViewModel);
                binding.setLifecycleOwner(getViewLifecycleOwner());
                return new HeaderHolder(binding);
            } else if (viewType == TYPE_ITEM) {
                ScheduleItemBinding binding = ScheduleItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);

                binding.setViewModel(mViewModel);
                binding.setLifecycleOwner(getViewLifecycleOwner());
                return new ItemHolder(binding);
            }
            throw new RuntimeException();
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder instanceof ItemHolder) {
                Map<String, String> item = mCurrentList.get(position);
                boolean canRemove = mViewModel.canRemove(item);

                ((ItemHolder) holder).bind(item);
                holder.itemView.setOnLongClickListener(canRemove ? v -> {
                    showRemoveDialog(item);
                    return true;
                } : null);
                holder.itemView.setLongClickable(canRemove);
            }
        }

        @Override
        public int getItemCount() {
            return mCurrentList.size();
        }

        @Override
        public int getItemViewType(int position) {
            return position == 0 ? TYPE_CALENDAR : TYPE_ITEM;
        }

        // 날짜가 포함된 첫 번째 일정의 위치
        public int findPosition(String date) {
            for (int i = 0; i < mCurrentList.size(); i++) {
                if (DateUtil.isBetween(date, mCurrentList.get(i).get("startDate"), mCurrentList.get(i).get("endDate"))) {
                    return i;
                }
            }
            return RecyclerView.NO_POSITION;
        }

        public void submitList(List<Map<String, String>> list) {
            mCurrentList.clear();
            mCurrentList.addAll(list);
            notifyDataSetChanged();
        }
    }
}