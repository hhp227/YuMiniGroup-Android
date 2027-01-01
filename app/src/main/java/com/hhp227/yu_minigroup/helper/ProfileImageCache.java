package com.hhp227.yu_minigroup.helper;

import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.HttpException;
import com.bumptech.glide.load.Key;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.bumptech.glide.signature.ObjectKey;

import java.util.HashSet;
import java.util.Set;

/**
 * 프로필 사진은 바뀌어도 주소가 같다. 그래서 받은 사진을 정해진 시간 동안만 다시 쓰고, 내 사진을 바꾸면 바로 새로 받는다.
 * 메인 스레드에서만 쓴다.
 */
public class ProfileImageCache {
    private static final long MAX_AGE_MILLIS = 10 * 60 * 1000;

    // 사진을 등록하지 않은 사용자의 주소. Glide는 실패를 기억하지 않아 행이 보일 때마다 다시 요청하게 된다
    private static final Set<String> MISSING_URLS = new HashSet<>();

    private static long sVersion = System.currentTimeMillis();

    public static final RequestListener<Drawable> LISTENER = new RequestListener<Drawable>() {
        @Override
        public boolean onLoadFailed(@Nullable GlideException e, @Nullable Object model, @NonNull Target<Drawable> target, boolean isFirstResource) {
            if (e != null && model instanceof GlideUrl) {
                for (Throwable cause : e.getRootCauses()) {
                    // 연결이 끊겨 실패한 것은 다시 시도해야 하므로 사진이 없다고 답한 경우만 기억한다
                    if (cause instanceof HttpException && ((HttpException) cause).getStatusCode() == 404) {
                        MISSING_URLS.add(((GlideUrl) model).toStringUrl());
                    }
                }
            }
            return false;
        }

        @Override
        public boolean onResourceReady(@NonNull Drawable resource, @NonNull Object model, Target<Drawable> target, @NonNull DataSource dataSource, boolean isFirstResource) {
            return false;
        }
    };

    private ProfileImageCache() {
    }

    // 값이 바뀌면 Glide가 다른 사진으로 보고 새로 받는다
    public static Key getSignature() {
        refreshIfExpired();
        return new ObjectKey(sVersion);
    }

    public static boolean isMissing(String url) {
        refreshIfExpired();
        return MISSING_URLS.contains(url);
    }

    public static void clear() {
        sVersion = System.currentTimeMillis();
        MISSING_URLS.clear();
    }

    private static void refreshIfExpired() {
        if (System.currentTimeMillis() - sVersion >= MAX_AGE_MILLIS) {
            clear();
        }
    }
}
