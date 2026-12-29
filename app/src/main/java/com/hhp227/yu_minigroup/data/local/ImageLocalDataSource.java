package com.hhp227.yu_minigroup.data.local;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import androidx.exifinterface.media.ExifInterface;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.helper.Callback;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ImageLocalDataSource {
    private static final int MAX_LENGTH = 2048;

    private static final int MAX_BYTES = 1024 * 1024;

    private static final int MIN_QUALITY = 30;

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    /**
     * 기기의 사진을 최근에 추가된 순으로 offset부터 limit장까지 읽는다.
     */
    public void getImageList(int offset, int limit, Callback callback) {
        callback.onLoading();
        EXECUTOR.execute(() -> {
            try {
                List<Uri> imageList = queryImageList(offset, limit);

                mMainHandler.post(() -> callback.onSuccess(imageList));
            } catch (Exception e) {
                mMainHandler.post(() -> callback.onFailure(e));
            }
        });
    }

    /**
     * 사진을 회전 정보까지 반영해 1MB 이하의 JPEG로 만든다.
     */
    public void compressImage(Uri uri, Callback callback) {
        callback.onLoading();
        EXECUTOR.execute(() -> {
            try {
                byte[] imageData = compress(decode(uri));

                mMainHandler.post(() -> callback.onSuccess(imageData));
            } catch (Exception | OutOfMemoryError e) {
                mMainHandler.post(() -> callback.onFailure(e));
            }
        });
    }

    private List<Uri> queryImageList(int offset, int limit) {
        List<Uri> imageList = new ArrayList<>();
        String sortOrder = MediaStore.Images.Media.DATE_ADDED + " DESC, " + MediaStore.Images.Media._ID + " DESC";

        try (Cursor cursor = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new String[]{MediaStore.Images.Media._ID}, null, null, sortOrder)) {
            if (cursor != null && cursor.moveToPosition(offset)) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);

                do {
                    imageList.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursor.getLong(idColumn)));
                } while (imageList.size() < limit && cursor.moveToNext());
            }
        }
        return imageList;
    }

    private Bitmap decode(Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        int sampleSize = 1;

        options.inJustDecodeBounds = true;
        try (InputStream inputStream = open(uri)) {
            BitmapFactory.decodeStream(inputStream, null, options);
        }
        while (Math.max(options.outWidth, options.outHeight) / sampleSize > MAX_LENGTH) {
            sampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sampleSize;
        try (InputStream inputStream = open(uri)) {
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream, null, options);

            if (bitmap == null) {
                throw new IOException("이미지를 읽을 수 없습니다.");
            }
            return flatten(rotate(bitmap, uri));
        }
    }

    private Bitmap rotate(Bitmap bitmap, Uri uri) {
        Matrix matrix = new Matrix();

        try (InputStream inputStream = open(uri)) {
            ExifInterface exifInterface = new ExifInterface(inputStream);

            if (exifInterface.isFlipped()) {
                matrix.postScale(-1, 1);
            }
            matrix.postRotate(exifInterface.getRotationDegrees());
        } catch (IOException e) {
            // 회전 정보가 없는 형식이면 그대로 쓴다
            matrix.reset();
        }
        return matrix.isIdentity() ? bitmap : Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
    }

    // JPEG에는 투명도가 없어 투명한 부분이 검게 나오므로 흰 바탕에 그린다
    private Bitmap flatten(Bitmap bitmap) {
        if (bitmap.hasAlpha()) {
            Bitmap result = Bitmap.createBitmap(bitmap.getWidth(), bitmap.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(result);

            canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(bitmap, 0, 0, null);
            return result;
        } else {
            return bitmap;
        }
    }

    // 품질을 먼저 낮추고, 그래도 크면 크기를 줄인다
    private byte[] compress(Bitmap bitmap) {
        int quality = 90;
        byte[] imageData = toJpeg(bitmap, quality);

        while (imageData.length > MAX_BYTES) {
            if (quality > MIN_QUALITY) {
                quality -= 5;
            } else {
                bitmap = Bitmap.createScaledBitmap(bitmap, Math.max(1, (int) (bitmap.getWidth() * 0.85f)), Math.max(1, (int) (bitmap.getHeight() * 0.85f)), true);
            }
            imageData = toJpeg(bitmap, quality);
        }
        return imageData;
    }

    private byte[] toJpeg(Bitmap bitmap, int quality) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream);
        return outputStream.toByteArray();
    }

    private InputStream open(Uri uri) throws IOException {
        InputStream inputStream = getContentResolver().openInputStream(uri);

        if (inputStream == null) {
            throw new IOException("이미지를 읽을 수 없습니다.");
        }
        return inputStream;
    }

    private ContentResolver getContentResolver() {
        return AppController.getInstance().getContentResolver();
    }
}
