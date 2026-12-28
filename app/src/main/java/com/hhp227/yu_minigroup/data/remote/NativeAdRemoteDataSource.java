package com.hhp227.yu_minigroup.data.remote;

import android.content.Context;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.nativead.NativeAd;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.helper.Callback;

public class NativeAdRemoteDataSource {
    // 받은 광고는 다 쓴 뒤 호출한 쪽에서 destroy()로 해제해야 한다
    public void getNativeAd(Callback callback) {
        // 광고가 화면보다 오래 유지되므로 Activity가 아닌 Application context로 불러온다
        Context context = AppController.getInstance();

        callback.onLoading();
        new AdLoader.Builder(context, context.getString(R.string.native_ad))
                .forNativeAd(callback::onSuccess)
                .withAdListener(new AdListener() {
                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                        callback.onFailure(new Exception(loadAdError.getMessage()));
                    }
                })
                .build()
                .loadAd(new AdRequest.Builder().build());
    }
}
