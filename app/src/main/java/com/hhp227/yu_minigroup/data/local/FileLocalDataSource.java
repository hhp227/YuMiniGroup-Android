package com.hhp227.yu_minigroup.data.local;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.dto.LocalFile;
import com.hhp227.yu_minigroup.helper.Callback;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileLocalDataSource {
    private static final long MAX_BYTES = 2 * 1024 * 1024;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    /**
     * 선택한 파일의 이름과 크기를 읽는다. 보낼 수 없는 파일이면 이유를 담아 onFailure를 부른다.
     */
    public void getFile(Uri uri, Callback callback) {
        callback.onLoading();
        EXECUTOR.execute(() -> {
            try {
                LocalFile file = readFile(uri);

                mMainHandler.post(() -> callback.onSuccess(file));
            } catch (Exception e) {
                mMainHandler.post(() -> callback.onFailure(e));
            }
        });
    }

    private LocalFile readFile(Uri uri) throws IOException {
        String mimeType = getContentResolver().getType(uri);
        String name = null;
        long size = -1;

        try (Cursor cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE);

                name = nameColumn >= 0 ? cursor.getString(nameColumn) : null;
                size = sizeColumn >= 0 && !cursor.isNull(sizeColumn) ? cursor.getLong(sizeColumn) : -1;
            }
        }
        // 클라우드 문서처럼 크기를 알려주지 않는 파일은 직접 읽어서 잰다
        if (size < 0) {
            size = measure(uri);
        }
        if (size == 0) {
            throw new IOException("빈 파일은 보낼 수 없습니다.");
        } else if (size > MAX_BYTES) {
            throw new IOException("2MB 이하의 파일만 보낼 수 있습니다.");
        }
        return new LocalFile(uri, name != null ? name : "파일", size, mimeType != null ? mimeType : "application/octet-stream");
    }

    private long measure(Uri uri) throws IOException {
        byte[] buffer = new byte[8192];
        long size = 0;

        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new FileNotFoundException("파일을 읽을 수 없습니다.");
            }
            int count = inputStream.read(buffer);

            while (count >= 0 && size <= MAX_BYTES) {
                size += count;
                count = inputStream.read(buffer);
            }
        }
        return size;
    }

    private ContentResolver getContentResolver() {
        return AppController.getInstance().getContentResolver();
    }
}
