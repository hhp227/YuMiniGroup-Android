package com.hhp227.yu_minigroup.ui;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;

/**
 * 게시글에 첨부된 유튜브 영상을 재생하는 16:9 뷰. YouTube 앱이 없어도 재생된다
 */
public class YouTubeWebView extends WebView implements LifecycleEventObserver {
    private static final String TAG = YouTubeWebView.class.getSimpleName();

    private final OnBackPressedCallback mBackPressedCallback = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            exitFullscreen();
        }
    };

    private final ComponentActivity mActivity;

    private View mFullscreenView;

    private WebChromeClient.CustomViewCallback mFullscreenCallback;

    public YouTubeWebView(@NonNull Context context) {
        super(context);
        mActivity = findActivity(context);

        getSettings().setJavaScriptEnabled(true);
        setBackgroundColor(Color.BLACK);
        setVerticalScrollBarEnabled(false);
        setHorizontalScrollBarEnabled(false);
        setWebViewClient(new WebViewClient() {
            // 영상 제목이나 YouTube 로고를 누르면 이 뷰 안에서 이동하지 않고 YouTube 앱이나 브라우저로 연다
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                openExternal(url);
                return true;
            }
        });
        setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                enterFullscreen(view, callback);
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });
        if (mActivity != null) {
            mActivity.getLifecycle().addObserver(this);
            mActivity.getOnBackPressedDispatcher().addCallback(mBackPressedCallback);
        }
    }

    public void loadVideo(String videoId) {
        String html = "<!DOCTYPE html><html><head>"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<style>body{margin:0;background:#000}iframe{position:absolute;width:100%;height:100%;border:0}</style>"
                + "</head><body><iframe src=\"https://www.youtube.com/embed/" + Uri.encode(videoId) + "?playsinline=1\""
                + " referrerpolicy=\"strict-origin-when-cross-origin\""
                + " allow=\"autoplay; encrypted-media; fullscreen; picture-in-picture\" allowfullscreen></iframe></body></html>";

        // YouTube는 어느 앱에서 재생하는지 알 수 없으면 오류 153으로 막는다. 앱 ID로 만든 주소를 baseUrl로 주면 Referer로 전달된다
        loadDataWithBaseURL("https://" + getContext().getPackageName(), html, "text/html", "UTF-8", null);
    }

    /**
     * 화면에서 뺄 때 호출한다. 이후에는 다시 쓸 수 없다
     */
    public void release() {
        exitFullscreen();
        if (mActivity != null) {
            mActivity.getLifecycle().removeObserver(this);
        }
        mBackPressedCallback.remove();
        if (getParent() instanceof ViewGroup) {
            ((ViewGroup) getParent()).removeView(this);
        }
        destroy();
    }

    @Override
    public void onStateChanged(@NonNull LifecycleOwner source, @NonNull Lifecycle.Event event) {
        if (event == Lifecycle.Event.ON_RESUME) {
            onResume();
        } else if (event == Lifecycle.Event.ON_PAUSE) {
            onPause();
        } else if (event == Lifecycle.Event.ON_DESTROY) {
            release();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int height = MeasureSpec.getSize(widthMeasureSpec) * 9 / 16;

        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    private void enterFullscreen(View view, WebChromeClient.CustomViewCallback callback) {
        if (mActivity == null || mFullscreenView != null) {
            callback.onCustomViewHidden();
        } else {
            WindowInsetsControllerCompat controller = getInsetsController();

            mFullscreenView = view;
            mFullscreenCallback = callback;
            view.setBackgroundColor(Color.BLACK);
            ((ViewGroup) mActivity.getWindow().getDecorView()).addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsetsCompat.Type.systemBars());
            mBackPressedCallback.setEnabled(true);
        }
    }

    private void exitFullscreen() {
        if (mFullscreenView != null) {
            WebChromeClient.CustomViewCallback callback = mFullscreenCallback;

            ((ViewGroup) mActivity.getWindow().getDecorView()).removeView(mFullscreenView);
            mFullscreenView = null;
            mFullscreenCallback = null;
            getInsetsController().show(WindowInsetsCompat.Type.systemBars());
            mBackPressedCallback.setEnabled(false);
            callback.onCustomViewHidden();
        }
    }

    private WindowInsetsControllerCompat getInsetsController() {
        return WindowCompat.getInsetsController(mActivity.getWindow(), mActivity.getWindow().getDecorView());
    }

    private void openExternal(String url) {
        Uri uri = Uri.parse(url);

        if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) {
            try {
                getContext().startActivity(new Intent(Intent.ACTION_VIEW, uri));
            } catch (ActivityNotFoundException e) {
                Log.w(TAG, "링크를 열 앱이 없음: " + url);
            }
        }
    }

    private static ComponentActivity findActivity(Context context) {
        Context current = context;

        while (current instanceof ContextWrapper && !(current instanceof Activity)) {
            current = ((ContextWrapper) current).getBaseContext();
        }
        return current instanceof ComponentActivity ? (ComponentActivity) current : null;
    }
}
