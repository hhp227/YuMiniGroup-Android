package com.hhp227.yu_minigroup.data;

import android.net.Uri;

import com.hhp227.yu_minigroup.data.local.ImageLocalDataSource;
import com.hhp227.yu_minigroup.helper.Callback;

public class ImageRepository {
    private final ImageLocalDataSource mImageLocalDataSource = new ImageLocalDataSource();

    public void getImageList(int offset, int limit, Callback callback) {
        mImageLocalDataSource.getImageList(offset, limit, callback);
    }

    public void compressImage(Uri uri, Callback callback) {
        mImageLocalDataSource.compressImage(uri, callback);
    }
}
