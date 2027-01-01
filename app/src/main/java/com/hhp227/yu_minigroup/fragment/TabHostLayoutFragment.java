package com.hhp227.yu_minigroup.fragment;

import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentPagerAdapter;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.tabs.TabLayout;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.activity.CreateArticleActivity;
import com.hhp227.yu_minigroup.activity.CreateScheduleActivity;
import com.hhp227.yu_minigroup.databinding.FragmentTabHostLayoutBinding;
import com.hhp227.yu_minigroup.handler.OnFragmentTabScrollListener;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class TabHostLayoutFragment extends Fragment {
    private static final String IS_ADMIN = "admin";
    private static final String GROUP_ID = "grp_id";
    private static final String GROUP_NAME = "grp_nm";
    private static final String GROUP_IMAGE = "grp_img";
    private static final String KEY = "key";

    public ActivityResultLauncher<Intent> mCreateArticleResultLauncher;

    private ActivityResultLauncher<Intent> mCreateScheduleResultLauncher;

    private boolean mIsAdmin;

    private String mGroupId, mGroupName, mGroupImage, mKey;

    private FragmentTabHostLayoutBinding mBinding;

    public static TabHostLayoutFragment newInstance(boolean isAdmin, String groupId, String groupName, String groupImage, String key) {
        TabHostLayoutFragment fragment = new TabHostLayoutFragment();
        Bundle args = new Bundle();

        args.putBoolean(IS_ADMIN, isAdmin);
        args.putString(GROUP_ID, groupId);
        args.putString(GROUP_NAME, groupName);
        args.putString(GROUP_IMAGE, groupImage);
        args.putString(KEY, key);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mIsAdmin = getArguments().getBoolean(IS_ADMIN);
            mGroupId = getArguments().getString(GROUP_ID);
            mGroupName = getArguments().getString(GROUP_NAME);
            mGroupImage = getArguments().getString(GROUP_IMAGE);
            mKey = getArguments().getString(KEY);
        }
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentTabHostLayoutBinding.inflate(inflater, container, false);
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Tab1Fragment tab1Fragment = Tab1Fragment.newInstance(mIsAdmin, mGroupId, mGroupName, mGroupImage, mKey);
        mCreateArticleResultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), tab1Fragment::onCreateArticleActivityResult);
        mCreateScheduleResultLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), this::onCreateScheduleActivityResult);
        AppCompatActivity activity = (AppCompatActivity) getActivity();
        List<Fragment> fragmentList = Stream.<Fragment>builder()
                .add(tab1Fragment)
                .add(Tab2Fragment.newInstance(mIsAdmin, mKey))
                .add(Tab3Fragment.newInstance(mGroupId, mKey))
                .add(Tab4Fragment.newInstance(mIsAdmin, mGroupId, mGroupImage, mKey))
                .build()
                .collect(Collectors.toList());
        FragmentPagerAdapter adapter = new FragmentPagerAdapter(getChildFragmentManager(), FragmentPagerAdapter.BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {
            @NonNull
            @Override
            public Fragment getItem(int position) {
                return fragmentList.get(position);
            }

            @Override
            public int getCount() {
                return fragmentList.size();
            }
        };

        if (activity != null) {
            activity.setSupportActionBar(mBinding.toolbar);
            if (activity.getSupportActionBar() != null) {
                activity.getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                activity.getSupportActionBar().setTitle(mGroupName);
            }
        }
        Arrays.stream(getResources().getStringArray(R.array.tab_names)).forEach(s -> mBinding.tabLayout.addTab(mBinding.tabLayout.newTab().setText(s)));
        mBinding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int position = tab.getPosition();

                mBinding.viewPager.setCurrentItem(position);
                mBinding.fab.setVisibility(position > 1 ? View.GONE : View.VISIBLE);
                // 옮겨간 탭의 목록이 중간에 있으면 헤더를 접어 목록 위치와 맞춘다
                if (!((OnFragmentTabScrollListener) fragmentList.get(position)).isScrolledToTop()) {
                    appbarLayoutCollapse();
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
        mBinding.viewPager.addOnPageChangeListener(new TabLayout.TabLayoutOnPageChangeListener(mBinding.tabLayout));
        mBinding.viewPager.setOffscreenPageLimit(getResources().getStringArray(R.array.tab_names).length);
        mBinding.viewPager.setAdapter(adapter);
        mBinding.fab.setOnClickListener(v -> {
            if (mBinding.tabLayout.getSelectedTabPosition() == 0) {
                Intent intent = new Intent(getActivity(), CreateArticleActivity.class);

                intent.putExtra("grp_id", mGroupId);
                intent.putExtra("grp_nm", mGroupName);
                intent.putExtra("grp_img", mGroupImage);
                intent.putExtra("grp_key", mKey);
                intent.putExtra("type", 0);
                mCreateArticleResultLauncher.launch(intent);
            } else {
                Intent intent = new Intent(getActivity(), CreateScheduleActivity.class);

                intent.putExtra("grp_key", mKey);
                mCreateScheduleResultLauncher.launch(intent);
            }
        });

        // 경북대 소모임에는 없음
        // Firebase로 만든 그룹은 커버가 없으면 이미지가 null이므로 기본 헤더를 그대로 쓴다
        if (mGroupImage != null && !mGroupImage.contains("share_nophoto")) {
            Glide.with(this)
                    .load(mGroupImage)
                    .apply(RequestOptions.placeholderOf(R.drawable.image_placeholder).error(R.drawable.image_placeholder))
                    .into(mBinding.ivHeader);
            mBinding.ivTitle.setVisibility(View.INVISIBLE);
            mBinding.gradient.setVisibility(View.VISIBLE);
            if (activity != null && activity.getWindow() != null) {
                activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
                activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
                activity.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
                activity.getWindow().setStatusBarColor(Color.TRANSPARENT);
            }
            ViewGroup.LayoutParams toolbarLayoutParams = mBinding.toolbar.getLayoutParams();
            toolbarLayoutParams.height = toolbarLayoutParams.height + getStatusBarHeight();

            mBinding.toolbar.setPadding(0, getStatusBarHeight(), 0, 0);
            mBinding.toolbar.setLayoutParams(toolbarLayoutParams);
            LinearLayout.LayoutParams toolbarLayoutLayoutParams = (LinearLayout.LayoutParams) mBinding.collapsingToolbar.getLayoutParams();
            toolbarLayoutLayoutParams.height = toolbarLayoutLayoutParams.height + getStatusBarHeight();

            mBinding.collapsingToolbar.setLayoutParams(toolbarLayoutLayoutParams);
        } else {
            mBinding.ivTitle.setVisibility(View.VISIBLE);
            mBinding.gradient.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding.viewPager.clearOnPageChangeListeners();
        mBinding.tabLayout.clearOnTabSelectedListeners();
        mBinding.tabLayout.removeAllTabs();
        mBinding = null;
        mCreateArticleResultLauncher = null;
        mCreateScheduleResultLauncher = null;
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        switch (newConfig.orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:

                // 툴바, 탭레이아웃 간격 벌어짐 귀찮아서 나중에...
                break;
        }
    }

    public void onProfileActivityResult(ActivityResult result) {
        getChildFragmentManager().getFragments().forEach(fragment -> {
            if (fragment instanceof Tab1Fragment) {
                ((Tab1Fragment) fragment).onProfileActivityResult(result);
            } else if (fragment instanceof Tab3Fragment) {
                ((Tab3Fragment) fragment).onProfileActivityResult(result);
            } else if (fragment instanceof Tab4Fragment) {
                ((Tab4Fragment) fragment).onProfileActivityResult(result);
            }
        });
    }

    private void onCreateScheduleActivityResult(ActivityResult result) {
        for (Fragment fragment : getChildFragmentManager().getFragments()) {
            if (fragment instanceof Tab2Fragment) {
                ((Tab2Fragment) fragment).onCreateScheduleActivityResult(result);
            }
        }
    }

    public void appbarLayoutExpand() {
        mBinding.appbarLayout.setExpanded(true);
    }

    public void appbarLayoutCollapse() {
        mBinding.appbarLayout.setExpanded(false);
    }

    private int getStatusBarHeight() {
        int result = 0;
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");

        if (resourceId > 0) {
            result = getResources().getDimensionPixelSize(resourceId);
        }
        return result;
    }
}
