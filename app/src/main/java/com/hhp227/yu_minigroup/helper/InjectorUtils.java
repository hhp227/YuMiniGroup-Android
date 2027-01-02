package com.hhp227.yu_minigroup.helper;

import static androidx.lifecycle.SavedStateHandleSupport.createSavedStateHandle;

import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.viewmodel.ViewModelInitializer;

import com.hhp227.yu_minigroup.data.AppUpdateRepository;
import com.hhp227.yu_minigroup.data.ArticleRepository;
import com.hhp227.yu_minigroup.data.AuthRepository;
import com.hhp227.yu_minigroup.data.ChatRepository;
import com.hhp227.yu_minigroup.data.FileRepository;
import com.hhp227.yu_minigroup.data.GroupRepository;
import com.hhp227.yu_minigroup.data.ImageRepository;
import com.hhp227.yu_minigroup.data.NativeAdRepository;
import com.hhp227.yu_minigroup.data.NotificationRepository;
import com.hhp227.yu_minigroup.data.ProfileRepository;
import com.hhp227.yu_minigroup.data.ReplyRepository;
import com.hhp227.yu_minigroup.data.ScheduleRepository;
import com.hhp227.yu_minigroup.data.TimetableRepository;
import com.hhp227.yu_minigroup.data.UserRepository;
import com.hhp227.yu_minigroup.viewmodel.ArticleViewModel;
import com.hhp227.yu_minigroup.viewmodel.ChatListViewModel;
import com.hhp227.yu_minigroup.viewmodel.ChatViewModel;
import com.hhp227.yu_minigroup.viewmodel.CreateArticleViewModel;
import com.hhp227.yu_minigroup.viewmodel.CreateGroupViewModel;
import com.hhp227.yu_minigroup.viewmodel.CreateScheduleViewModel;
import com.hhp227.yu_minigroup.viewmodel.DefaultSettingViewModel;
import com.hhp227.yu_minigroup.viewmodel.FindGroupViewModel;
import com.hhp227.yu_minigroup.viewmodel.GroupInfoViewModel;
import com.hhp227.yu_minigroup.viewmodel.GroupMainViewModel;
import com.hhp227.yu_minigroup.viewmodel.LoginViewModel;
import com.hhp227.yu_minigroup.viewmodel.MainViewModel;
import com.hhp227.yu_minigroup.viewmodel.MemberManagementViewModel;
import com.hhp227.yu_minigroup.viewmodel.MockTimeTableViewModel;
import com.hhp227.yu_minigroup.viewmodel.NotificationViewModel;
import com.hhp227.yu_minigroup.viewmodel.ProfileViewModel;
import com.hhp227.yu_minigroup.viewmodel.RequestViewModel;
import com.hhp227.yu_minigroup.viewmodel.SemesterTimeTableViewModel;
import com.hhp227.yu_minigroup.viewmodel.SplashViewModel;
import com.hhp227.yu_minigroup.viewmodel.Tab1ViewModel;
import com.hhp227.yu_minigroup.viewmodel.Tab2ViewModel;
import com.hhp227.yu_minigroup.viewmodel.Tab3ViewModel;
import com.hhp227.yu_minigroup.viewmodel.Tab4ViewModel;
import com.hhp227.yu_minigroup.viewmodel.UpdateReplyViewModel;
import com.hhp227.yu_minigroup.viewmodel.UserViewModel;

/**
 * ViewModel에 필요한 Repository를 만들어 넣어준다. Repository를 받는 ViewModel을 새로 만들면 여기에 등록해야 한다.
 * DataSource가 페이지 위치, 그룹 키, 리스너를 가지고 있어 화면끼리 섞이지 않도록 Repository는 공유하지 않고 매번 새로 만든다.
 */
public final class InjectorUtils {
    private static final ViewModelProvider.Factory VIEW_MODEL_FACTORY = ViewModelProvider.Factory.from(
            new ViewModelInitializer<>(ArticleViewModel.class, extras -> {
                SavedStateHandle savedStateHandle = createSavedStateHandle(extras);

                return new ArticleViewModel(
                        savedStateHandle,
                        new ArticleRepository(savedStateHandle.get("grp_id"), savedStateHandle.get("grp_key")),
                        new ReplyRepository(savedStateHandle.get("artl_key")),
                        new UserRepository()
                );
            }),
            new ViewModelInitializer<>(ChatListViewModel.class, extras -> new ChatListViewModel(new ChatRepository())),
            new ViewModelInitializer<>(ChatViewModel.class, extras -> new ChatViewModel(
                    createSavedStateHandle(extras),
                    new ChatRepository(),
                    new ImageRepository(),
                    new FileRepository(),
                    new NotificationRepository()
            )),
            new ViewModelInitializer<>(CreateArticleViewModel.class, extras -> {
                SavedStateHandle savedStateHandle = createSavedStateHandle(extras);

                return new CreateArticleViewModel(
                        savedStateHandle,
                        new ArticleRepository(savedStateHandle.get("grp_id"), savedStateHandle.get("grp_key"))
                );
            }),
            new ViewModelInitializer<>(CreateGroupViewModel.class, extras -> new CreateGroupViewModel(new GroupRepository())),
            new ViewModelInitializer<>(CreateScheduleViewModel.class, extras -> new CreateScheduleViewModel(
                    createSavedStateHandle(extras),
                    new ScheduleRepository()
            )),
            new ViewModelInitializer<>(DefaultSettingViewModel.class, extras -> new DefaultSettingViewModel(
                    createSavedStateHandle(extras),
                    new GroupRepository()
            )),
            new ViewModelInitializer<>(FindGroupViewModel.class, extras -> new FindGroupViewModel(new GroupRepository())),
            new ViewModelInitializer<>(GroupInfoViewModel.class, extras -> new GroupInfoViewModel(
                    createSavedStateHandle(extras),
                    new UserRepository()
            )),
            new ViewModelInitializer<>(GroupMainViewModel.class, extras -> new GroupMainViewModel(
                    new GroupRepository(),
                    new ArticleRepository(),
                    new NativeAdRepository()
            )),
            new ViewModelInitializer<>(LoginViewModel.class, extras -> new LoginViewModel(new AuthRepository())),
            new ViewModelInitializer<>(MainViewModel.class, extras -> new MainViewModel(
                    new AuthRepository(),
                    new NotificationRepository(),
                    new AppUpdateRepository()
            )),
            new ViewModelInitializer<>(MemberManagementViewModel.class, extras -> new MemberManagementViewModel(
                    createSavedStateHandle(extras),
                    new UserRepository()
            )),
            new ViewModelInitializer<>(MockTimeTableViewModel.class, extras -> new MockTimeTableViewModel(new TimetableRepository())),
            new ViewModelInitializer<>(NotificationViewModel.class, extras -> new NotificationViewModel(new NotificationRepository())),
            new ViewModelInitializer<>(ProfileViewModel.class, extras -> new ProfileViewModel(new ProfileRepository())),
            new ViewModelInitializer<>(RequestViewModel.class, extras -> new RequestViewModel(new GroupRepository())),
            new ViewModelInitializer<>(SemesterTimeTableViewModel.class, extras -> new SemesterTimeTableViewModel(new TimetableRepository())),
            new ViewModelInitializer<>(SplashViewModel.class, extras -> new SplashViewModel(new AuthRepository())),
            new ViewModelInitializer<>(Tab1ViewModel.class, extras -> {
                SavedStateHandle savedStateHandle = createSavedStateHandle(extras);

                return new Tab1ViewModel(
                        savedStateHandle,
                        new ArticleRepository(savedStateHandle.get("grp_id"), savedStateHandle.get("key")),
                        new GroupRepository()
                );
            }),
            new ViewModelInitializer<>(Tab2ViewModel.class, extras -> new Tab2ViewModel(createSavedStateHandle(extras), new ScheduleRepository())),
            new ViewModelInitializer<>(Tab3ViewModel.class, extras -> {
                SavedStateHandle savedStateHandle = createSavedStateHandle(extras);

                return new Tab3ViewModel(savedStateHandle, new UserRepository(savedStateHandle.get("key")));
            }),
            new ViewModelInitializer<>(Tab4ViewModel.class, extras -> new Tab4ViewModel(createSavedStateHandle(extras), new GroupRepository())),
            new ViewModelInitializer<>(UpdateReplyViewModel.class, extras -> {
                SavedStateHandle savedStateHandle = createSavedStateHandle(extras);

                return new UpdateReplyViewModel(savedStateHandle, new ReplyRepository(savedStateHandle.get("artl_key")));
            }),
            new ViewModelInitializer<>(UserViewModel.class, extras -> new UserViewModel(createSavedStateHandle(extras), new UserRepository()))
    );

    private InjectorUtils() {
    }

    public static ViewModelProvider.Factory provideViewModelFactory() {
        return VIEW_MODEL_FACTORY;
    }
}
