package com.hhp227.yu_minigroup.data;

import com.hhp227.yu_minigroup.data.remote.NativeAdRemoteDataSource;
import com.hhp227.yu_minigroup.helper.Callback;

public class NativeAdRepository {
    private final NativeAdRemoteDataSource mNativeAdRemoteDataSource = new NativeAdRemoteDataSource();

    public void getNativeAd(Callback callback) {
        mNativeAdRemoteDataSource.getNativeAd(callback);
    }
}
