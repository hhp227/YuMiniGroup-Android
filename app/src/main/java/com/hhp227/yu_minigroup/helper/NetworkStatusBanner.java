package com.hhp227.yu_minigroup.helper;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.NetworkRequest;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.hhp227.yu_minigroup.R;

/**
 * 인터넷이 끊기면 현재 화면 상단에 알림을 띄우고, 다시 연결되면 잠깐 알린 뒤 숨긴다.
 * Application에서 한 번만 start()하면 모든 Activity에 적용된다.
 * 터치를 가로채지 않으므로 알림이 떠 있어도 뒤의 툴바를 누를 수 있다.
 */
public class NetworkStatusBanner extends ConnectivityManager.NetworkCallback implements Application.ActivityLifecycleCallbacks {
    // Wi-Fi ↔ 모바일 데이터 전환처럼 순간적인 끊김은 알리지 않는다
    private static final long OFFLINE_CONFIRM_DELAY_MS = 1000;

    private static final long RECOVERED_DISPLAY_MS = 1800;

    private static final long FADE_DURATION_MS = 200;

    private enum State { HIDDEN, OFFLINE, RECOVERED }

    private final ConnectivityManager mConnectivityManager;

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private final Runnable mCheckNetwork = this::checkNetwork;

    private final Runnable mConfirmOffline = this::confirmOffline;

    private final Runnable mHideRecovered = () -> setState(State.HIDDEN);

    private State mState = State.HIDDEN;

    private boolean mIsConfirmingOffline;

    // 화면에 보이는 Activity. 백그라운드에서는 시스템이 네트워크를 막을 수 있어 판정하지 않는다
    @Nullable
    private Activity mActivity;

    private NetworkStatusBanner(Application application) {
        mConnectivityManager = (ConnectivityManager) application.getSystemService(Context.CONNECTIVITY_SERVICE);
    }

    public static void start(Application application) {
        NetworkStatusBanner banner = new NetworkStatusBanner(application);

        application.registerActivityLifecycleCallbacks(banner);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            banner.mConnectivityManager.registerDefaultNetworkCallback(banner);
        } else {
            NetworkRequest request = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();

            banner.mConnectivityManager.registerNetworkCallback(request, banner);
        }
    }

    // NetworkCallback은 별도 스레드에서 호출된다
    @Override
    public void onAvailable(@NonNull Network network) {
        mHandler.post(mCheckNetwork);
    }

    @Override
    public void onCapabilitiesChanged(@NonNull Network network, @NonNull NetworkCapabilities networkCapabilities) {
        mHandler.post(mCheckNetwork);
    }

    @Override
    public void onLost(@NonNull Network network) {
        mHandler.post(mCheckNetwork);
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        mActivity = activity;

        render(false);
        checkNetwork();
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (mActivity == activity) {
            mActivity = null;

            cancelConfirm();
        }
    }

    private void checkNetwork() {
        if (mActivity != null) {
            if (isOnline()) {
                cancelConfirm();
                if (mState == State.OFFLINE) {
                    setState(State.RECOVERED);
                    mHandler.postDelayed(mHideRecovered, RECOVERED_DISPLAY_MS);
                }
            } else if (mState != State.OFFLINE && !mIsConfirmingOffline) {
                mIsConfirmingOffline = true;

                mHandler.postDelayed(mConfirmOffline, OFFLINE_CONFIRM_DELAY_MS);
            }
        }
    }

    private void confirmOffline() {
        mIsConfirmingOffline = false;

        if (mActivity != null && !isOnline()) {
            mHandler.removeCallbacks(mHideRecovered);
            setState(State.OFFLINE);
        }
    }

    private void cancelConfirm() {
        mIsConfirmingOffline = false;

        mHandler.removeCallbacks(mConfirmOffline);
    }

    // VALIDATED까지 확인해 "Wi-Fi는 붙었지만 인터넷이 안 되는" 상태도 끊김으로 본다
    private boolean isOnline() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            NetworkCapabilities capabilities = mConnectivityManager.getNetworkCapabilities(mConnectivityManager.getActiveNetwork());
            return capabilities != null
                    && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        }
        NetworkInfo networkInfo = mConnectivityManager.getActiveNetworkInfo();
        return networkInfo != null && networkInfo.isConnected();
    }

    private void setState(State state) {
        mState = state;

        render(true);
    }

    private void render(boolean animated) {
        if (mActivity != null) {
            ViewGroup decorView = (ViewGroup) mActivity.getWindow().getDecorView();
            TextView bannerView = decorView.findViewById(R.id.network_status_banner);

            if (mState != State.HIDDEN) {
                TextView view = bannerView != null ? bannerView : addBannerView(decorView);
                boolean isOffline = mState == State.OFFLINE;

                view.animate().cancel();
                if (view.getVisibility() != View.VISIBLE) {
                    view.setAlpha(animated ? 0f : 1f);
                    view.setVisibility(View.VISIBLE);
                }
                view.setText(isOffline ? R.string.network_offline : R.string.network_recovered);
                ((GradientDrawable) view.getBackground()).setColor(Color.parseColor(isOffline ? "#F0323232" : "#F02E7D32"));
                view.animate().alpha(1f).setDuration(FADE_DURATION_MS);
            } else {
                if (bannerView != null) {
                    bannerView.animate().cancel();
                    if (animated) {
                        bannerView.animate().alpha(0f).setDuration(FADE_DURATION_MS)
                                .withEndAction(() -> bannerView.setVisibility(View.GONE));
                    } else {
                        bannerView.setVisibility(View.GONE);
                    }
                }
            }
        }
    }

    private TextView addBannerView(ViewGroup decorView) {
        TextView view = new TextView(decorView.getContext());
        GradientDrawable background = new GradientDrawable();
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);

        background.setCornerRadius(dp(decorView, 20));
        view.setId(R.id.network_status_banner);
        view.setBackground(background);
        view.setTextColor(Color.WHITE);
        view.setTextSize(13);
        view.setPadding(dp(decorView, 16), dp(decorView, 8), dp(decorView, 16), dp(decorView, 8));
        view.setVisibility(View.GONE);
        ViewCompat.setElevation(view, dp(decorView, 8));
        ViewCompat.setAccessibilityLiveRegion(view, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE);
        decorView.addView(view, layoutParams);
        updateTopOffset(decorView, view);
        // 화면 회전 등으로 상태바 높이가 바뀌면 위치를 다시 맞춘다
        decorView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> updateTopOffset(decorView, view));
        return view;
    }

    private static void updateTopOffset(View decorView, View view) {
        WindowInsetsCompat windowInsets = ViewCompat.getRootWindowInsets(decorView);
        Insets insets = windowInsets == null ? Insets.NONE
                : windowInsets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());

        view.setTranslationY(insets.top + dp(decorView, 8));
    }

    private static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
    }
}
