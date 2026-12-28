package com.hhp227.yu_minigroup.fragment;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.activity.ArticleActivity;
import com.hhp227.yu_minigroup.activity.CreateGroupActivity;
import com.hhp227.yu_minigroup.activity.FindGroupActivity;
import com.hhp227.yu_minigroup.activity.GroupActivity;
import com.hhp227.yu_minigroup.activity.MainActivity;
import com.hhp227.yu_minigroup.activity.NotificationActivity;
import com.hhp227.yu_minigroup.activity.RequestActivity;
import com.hhp227.yu_minigroup.adapter.GroupGridAdapter;
import com.hhp227.yu_minigroup.databinding.FragmentGroupMainBinding;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.dto.RecentArticleItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.handler.OnFragmentGroupMainEventListener;
import com.hhp227.yu_minigroup.viewmodel.GroupInfoViewModel;
import com.hhp227.yu_minigroup.viewmodel.GroupMainViewModel;
import com.hhp227.yu_minigroup.viewmodel.NotificationViewModel;

import static com.hhp227.yu_minigroup.adapter.GroupGridAdapter.TYPE_AD;
import static com.hhp227.yu_minigroup.adapter.GroupGridAdapter.TYPE_GROUP;

public class GroupMainFragment extends Fragment implements OnFragmentGroupMainEventListener {
    private static final long SLIDER_DELAY_MILLIS = 8000L;

    private GroupGridAdapter mAdapter;

    private FragmentGroupMainBinding mBinding;

    private GroupMainViewModel mViewModel;

    private NotificationViewModel mNotificationViewModel;

    private View mNotificationView;

    private ActivityResultLauncher<Intent> mActivityResultLauncher;

    private Handler mSliderHandler;

    private Runnable mSliderRunnable;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setHasOptionsMenu(true);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentGroupMainBinding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this).get(GroupMainViewModel.class);
        mNotificationViewModel = new ViewModelProvider(this).get(NotificationViewModel.class);
        mAdapter = new GroupGridAdapter();
        mSliderHandler = new Handler(Looper.getMainLooper());
        mSliderRunnable = new Runnable() {
            @Override
            public void run() {
                if (mBinding != null && mAdapter != null) {
                    mAdapter.moveSliderPager();
                    mSliderHandler.postDelayed(this, SLIDER_DELAY_MILLIS);
                }
            }
        };
        mActivityResultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                mViewModel.refresh();
                ((MainActivity) requireActivity()).updateProfileImage();
            } else {
                mViewModel.refreshRecentArticleList();
            }
        });
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(getViewLifecycleOwner());
        mBinding.setHandler(this);
        mBinding.setSpanCount(getResources().getInteger(R.integer.group_main_span_count));
        mBinding.setOnSpanSizeListener(position -> mAdapter.getItemViewType(position) == TYPE_AD || mAdapter.getItemViewType(position) == TYPE_GROUP ? 1 : mBinding.getSpanCount());
        ((MainActivity) requireActivity()).setAppBar(mBinding.toolbar, getString(R.string.main));
        mAdapter.setHasStableIds(true);
        mAdapter.setOnItemClickListener((v, position) -> {
            if (mAdapter.getCurrentList().get(position).getValue() instanceof GroupItem) {
                GroupItem groupItem = (GroupItem) mAdapter.getCurrentList().get(position).getValue();
                Intent intent = new Intent(getContext(), GroupActivity.class);

                intent.putExtra("admin", groupItem.isAdmin());
                intent.putExtra("grp_id", groupItem.getId());
                intent.putExtra("grp_nm", groupItem.getName());
                intent.putExtra("grp_img", groupItem.getImage()); // 경북대 소모임에는 없음
                intent.putExtra("key", mAdapter.getKey(position));
                mActivityResultLauncher.launch(intent);
            }
        });
        mAdapter.setOnClickListener(v -> {
            switch (v.getId()) {
                case R.id.b_find:
                case R.id.tv_recommend_more:
                    mActivityResultLauncher.launch(new Intent(getContext(), FindGroupActivity.class));
                    return;
                case R.id.b_create:
                    mActivityResultLauncher.launch(new Intent(getContext(), CreateGroupActivity.class));
            }
        });
        mAdapter.setOnRecentArticleClickListener(this::openArticle);
        mAdapter.setOnRecommendGroupClickListener(this::showGroupInfo);
        getChildFragmentManager().setFragmentResultListener(GroupInfoFragment.REQUEST_JOIN, getViewLifecycleOwner(), (requestKey, result) -> mViewModel.refresh());
        mBinding.rvGroup.setAdapter(mAdapter);
        mBinding.srlGroup.setColorSchemeResources(android.R.color.holo_blue_bright, android.R.color.holo_green_light, android.R.color.holo_orange_light, android.R.color.holo_red_light);
        mBinding.bnvGroupButton.getMenu().getItem(0).setCheckable(false);
        if (mViewModel.getUser() == null) {
            ((MainActivity) requireActivity()).logout();
        }
        observeViewModelData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        stopSlider();
        mBinding = null;
        mNotificationView = null;
        mAdapter = null;
        mSliderHandler = null;
        mSliderRunnable = null;
        mActivityResultLauncher = null;
    }

    @Override
    public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
        inflater.inflate(R.menu.group_main, menu);
        mNotificationView = menu.findItem(R.id.action_notification).getActionView();

        mNotificationView.setOnClickListener(v -> startActivity(new Intent(getContext(), NotificationActivity.class)));
        updateNotificationIcon();
        super.onCreateOptionsMenu(menu, inflater);
    }

    @Override
    public void onResume() {
        super.onResume();
        startSlider();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopSlider();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        mBinding.setSpanCount(getResources().getInteger(R.integer.group_main_span_count));
    }

    @Override
    public void onRefresh() {
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            mBinding.srlGroup.setRefreshing(false);
            mViewModel.refresh();
        }, 1700);
    }

    @Override
    public boolean onNavigationItemSelected(MenuItem item) {
        item.setCheckable(false);
        switch (item.getItemId()) {
            case R.id.navigation_find:
                mActivityResultLauncher.launch(new Intent(getContext(), FindGroupActivity.class));
                return true;
            case R.id.navigation_request:
                startActivity(new Intent(getContext(), RequestActivity.class));
                return true;
            case R.id.navigation_create:
                mActivityResultLauncher.launch(new Intent(getContext(), CreateGroupActivity.class));
                return true;
        }
        return false;
    }

    private void observeViewModelData() {
        mNotificationViewModel.hasUnread().observe(getViewLifecycleOwner(), hasUnread -> updateNotificationIcon());
        mViewModel.getItemList().observe(getViewLifecycleOwner(), groupItemList -> {
            mAdapter.submitList(groupItemList);
            if (mAdapter.hasAdvertisement()) {
                mViewModel.fetchNativeAd();
            }
        });
        mViewModel.getNativeAd().observe(getViewLifecycleOwner(), nativeAd -> mAdapter.submitNativeAd(nativeAd));
        mViewModel.getPopularItemList().observe(getViewLifecycleOwner(), groupItemList -> mAdapter.submitPopularGroupList(groupItemList));
        mViewModel.getRecentArticleItemList().observe(getViewLifecycleOwner(), recentArticleItemList -> mAdapter.submitRecentArticleList(recentArticleItemList));
        mViewModel.getRecommendedGroupItemList().observe(getViewLifecycleOwner(), groupItemList -> mAdapter.submitRecommendedGroupList(groupItemList));
        mViewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Snackbar.make(requireView(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void openArticle(RecentArticleItem item) {
        GroupItem groupItem = item.getGroup();
        ArticleItem articleItem = item.getArticle();
        User user = mViewModel.getUser();
        Intent intent = new Intent(getContext(), ArticleActivity.class);

        intent.putExtra("admin", groupItem.isAdmin());
        intent.putExtra("grp_id", groupItem.getId());
        intent.putExtra("grp_nm", groupItem.getName());
        intent.putExtra("grp_img", groupItem.getImage());
        intent.putExtra("position", 0);
        intent.putExtra("auth", articleItem.isAuth() || user != null && user.getUid().equals(articleItem.getUid()));
        intent.putExtra("isbottom", false);
        intent.putExtra("grp_key", item.getGroupKey());
        intent.putExtra("artl_key", item.getArticleKey());
        mActivityResultLauncher.launch(intent);
    }

    private void showGroupInfo(String key, GroupItem groupItem) {
        if (getChildFragmentManager().findFragmentByTag("dialog") == null) {
            Bundle args = new Bundle();
            GroupInfoFragment fragment = GroupInfoFragment.newInstance();

            args.putString("grp_id", groupItem.getId());
            args.putString("grp_nm", groupItem.getName());
            args.putString("img", groupItem.getImage());
            args.putString("info", groupItem.getInfo());
            args.putString("desc", groupItem.getDescription());
            args.putString("type", groupItem.getJoinType());
            args.putInt("btn_type", GroupInfoViewModel.TYPE_REQUEST);
            args.putString("key", key);
            fragment.setArguments(args);
            fragment.show(getChildFragmentManager(), "dialog");
        }
    }

    private void updateNotificationIcon() {
        if (mNotificationView != null && mNotificationViewModel != null) {
            boolean hasUnread = Boolean.TRUE.equals(mNotificationViewModel.hasUnread().getValue());

            ((ImageView) mNotificationView.findViewById(R.id.iv_notification)).setImageResource(hasUnread ? R.drawable.ic_notifications_white_24dp : R.drawable.ic_notifications_none_white_24dp);
            mNotificationView.findViewById(R.id.v_badge).setVisibility(hasUnread ? View.VISIBLE : View.GONE);
        }
    }

    private void startSlider() {
        stopSlider();
        if (mSliderHandler != null && mSliderRunnable != null) {
            mSliderHandler.postDelayed(mSliderRunnable, SLIDER_DELAY_MILLIS);
        }
    }

    private void stopSlider() {
        if (mSliderHandler != null && mSliderRunnable != null) {
            mSliderHandler.removeCallbacks(mSliderRunnable);
        }
    }
}
