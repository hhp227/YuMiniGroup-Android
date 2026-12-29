package com.hhp227.yu_minigroup.dto;

import android.net.Uri;

public class LocalFile {
    private final Uri uri;

    private final String name;

    private final long size;

    private final String mimeType;

    public LocalFile(Uri uri, String name, long size, String mimeType) {
        this.uri = uri;
        this.name = name;
        this.size = size;
        this.mimeType = mimeType;
    }

    public Uri getUri() {
        return uri;
    }

    public String getName() {
        return name;
    }

    public long getSize() {
        return size;
    }

    public String getMimeType() {
        return mimeType;
    }
}
