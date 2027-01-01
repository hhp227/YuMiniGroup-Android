package com.hhp227.yu_minigroup.helper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.hhp227.yu_minigroup.R;

public final class StoreHelper {
    private static final String STORE_URI = "market://details?id=";

    private static final String STORE_WEB_URL = "https://play.google.com/store/apps/details?id=";

    private StoreHelper() {
    }

    /**
     * 이 앱의 Play 스토어 화면을 연다. 스토어 앱이 없으면 브라우저로 연다.
     */
    public static void openStore(Context context) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(STORE_URI + context.getPackageName())));
        } catch (ActivityNotFoundException e) {
            try {
                context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(STORE_WEB_URL + context.getPackageName())));
            } catch (ActivityNotFoundException exception) {
                Toast.makeText(context, R.string.update_store_failed, Toast.LENGTH_SHORT).show();
            }
        }
    }
}
