package com.hhp227.yu_minigroup.fragment;

import static android.app.Activity.RESULT_OK;
import static com.hhp227.yu_minigroup.viewmodel.GroupInfoViewModel.TYPE_CANCEL;
import static com.hhp227.yu_minigroup.viewmodel.GroupInfoViewModel.TYPE_REQUEST;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.hhp227.yu_minigroup.activity.MainActivity;
import com.hhp227.yu_minigroup.activity.RequestActivity;
import com.hhp227.yu_minigroup.databinding.FragmentGroupInfoBinding;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.helper.InjectorUtils;
import com.hhp227.yu_minigroup.viewmodel.GroupInfoViewModel;

public class GroupInfoFragment extends DialogFragment {
    public static final String REQUEST_JOIN = "request_join";

    private FragmentGroupInfoBinding mBinding;

    private GroupInfoViewModel mViewModel;

    public static GroupInfoFragment newInstance(String key, GroupItem groupItem, int buttonType) {
        Bundle args = new Bundle();
        GroupInfoFragment fragment = new GroupInfoFragment();

        args.putString("grp_id", groupItem.getId());
        args.putString("grp_nm", groupItem.getName());
        args.putString("img", groupItem.getImage());
        args.putString("info", groupItem.getInfo());
        args.putString("desc", groupItem.getDescription());
        args.putString("type", groupItem.getJoinType());
        args.putString("author", groupItem.getAuthor());
        args.putString("author_uid", groupItem.getAuthorUid());
        args.putInt("member_cnt", groupItem.getApprovedMemberCount());
        args.putLong("timestamp", groupItem.getTimestamp());
        args.putInt("btn_type", buttonType);
        args.putString("key", key);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);

        dialog.getWindow().requestFeature(Window.FEATURE_NO_TITLE);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        return dialog;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        mBinding = FragmentGroupInfoBinding.inflate(inflater, container, false);
        mViewModel = new ViewModelProvider(this, InjectorUtils.provideViewModelFactory()).get(GroupInfoViewModel.class);
        return mBinding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mBinding.setViewModel(mViewModel);
        mBinding.setLifecycleOwner(getViewLifecycleOwner());
        mBinding.setOnClose(this::dismiss);
        mBinding.tvDesciption.setMovementMethod(new ScrollingMovementMethod()); // 긴 설명은 스크롤해서 끝까지 볼 수 있게 한다
        observeViewModelData();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mBinding = null;
    }

    private void observeViewModelData() {
        mViewModel.getType().observe(getViewLifecycleOwner(), type -> {
            switch (type) {
                case TYPE_REQUEST:
                    // 메인화면의 추천 모임이나 인기 모임에서 신청하면 화면을 닫지 않고 목록만 갱신하게 한다
                    if (getActivity() instanceof MainActivity) {
                        getParentFragmentManager().setFragmentResult(REQUEST_JOIN, Bundle.EMPTY);
                        dismiss();
                        break;
                    }
                    Intent intent = new Intent(getContext(), MainActivity.class);

                    if (getActivity() != null) {
                        getActivity().setResult(RESULT_OK, intent);
                        getActivity().finish();
                    }
                    break;
                case TYPE_CANCEL:
                    if (getActivity() instanceof MainActivity) {
                        getParentFragmentManager().setFragmentResult(REQUEST_JOIN, Bundle.EMPTY);
                    } else {
                        ((RequestActivity) requireActivity()).refresh();
                    }
                    GroupInfoFragment.this.dismiss();
                    break;
            }
        });
        mViewModel.getMessage().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.isEmpty()) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
