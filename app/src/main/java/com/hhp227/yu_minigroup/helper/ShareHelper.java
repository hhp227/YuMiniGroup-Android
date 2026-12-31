package com.hhp227.yu_minigroup.helper;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.YouTubeItem;

/**
 * 게시글 공유. 게시글을 텍스트로 만들어 시스템 공유 창을 연다.
 */
public final class ShareHelper {
    private static final String PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=";

    private static final String YOUTUBE_URL = "https://youtu.be/";

    private ShareHelper() {
    }

    /**
     * @param isOpenGroup 승인 없이 가입하는 소모임인지. false면 본문과 영상 링크를 빼고 제목만 공유한다
     */
    public static void shareArticle(Context context, ArticleItem articleItem, boolean isOpenGroup) {
        Intent intent = new Intent(Intent.ACTION_SEND);

        intent.setType("text/plain");
        if (!TextUtils.isEmpty(articleItem.getTitle())) {
            intent.putExtra(Intent.EXTRA_SUBJECT, articleItem.getTitle());
        }
        intent.putExtra(Intent.EXTRA_TEXT, createShareText(context, articleItem, isOpenGroup));
        context.startActivity(Intent.createChooser(intent, "게시글 공유"));
    }

    private static String createShareText(Context context, ArticleItem articleItem, boolean isOpenGroup) {
        StringBuilder text = new StringBuilder();

        appendParagraph(text, articleItem.getTitle());
        if (isOpenGroup) {
            YouTubeItem youTubeItem = articleItem.getYoutube();

            appendParagraph(text, articleItem.getContent());
            if (youTubeItem != null && !TextUtils.isEmpty(youTubeItem.videoId)) {
                appendParagraph(text, YOUTUBE_URL + youTubeItem.videoId);
            }
        }
        appendParagraph(text, context.getString(R.string.app_name) + " 앱에서 보기\n" + PLAY_STORE_URL + context.getPackageName());
        return text.toString();
    }

    private static void appendParagraph(StringBuilder text, String paragraph) {
        if (paragraph == null || paragraph.trim().isEmpty()) {
            return;
        }
        if (text.length() > 0) {
            text.append("\n\n");
        }
        text.append(paragraph.trim());
    }
}
