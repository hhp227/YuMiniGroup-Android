package com.hhp227.yu_minigroup.adapter;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.arch.core.util.Function;
import androidx.databinding.BindingAdapter;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.model.GlideUrl;
import com.bumptech.glide.load.model.LazyHeaders;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.youtube.player.YouTubeInitializationResult;
import com.google.android.youtube.player.YouTubePlayer;
import com.google.android.youtube.player.YouTubePlayerView;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.activity.ArticleActivity;
import com.hhp227.yu_minigroup.dto.TimetableItem;
import com.hhp227.yu_minigroup.dto.YouTubeItem;
import com.hhp227.yu_minigroup.ui.SemesterTimetableView;
import com.hhp227.yu_minigroup.ui.TimetableView;
import com.hhp227.yu_minigroup.ui.calendar.ExtendedCalendarView;

import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.hhp227.yu_minigroup.adapter.GroupGridAdapter.TYPE_AD;
import static com.hhp227.yu_minigroup.adapter.GroupGridAdapter.TYPE_GROUP;
import static com.hhp227.yu_minigroup.viewmodel.YoutubeSearchViewModel.API_KEY;

public class BindingAdapters {
    /*로딩중이거나 로딩에 실패하면 공통 이미지를 보여준다.
    crossFade는 비율이 다른 placeholder와 겹치면 이미지가 찌그러지므로 함께 쓰지 않는다*/
    private static RequestOptions imageOptions(ImageView view) {
        RequestOptions options = RequestOptions.placeholderOf(R.drawable.image_placeholder).error(R.drawable.image_placeholder);
        ViewGroup.LayoutParams params = view.getLayoutParams();

        // 높이가 wrap_content면 뷰가 placeholder 크기로 측정되어 세로 이미지가 작게 디코딩되므로 화면 기준으로 고정한다
        if (params == null || params.height == ViewGroup.LayoutParams.WRAP_CONTENT) {
            DisplayMetrics metrics = view.getResources().getDisplayMetrics();
            return options.override(metrics.widthPixels, Math.max(metrics.widthPixels, metrics.heightPixels));
        }
        return options;
    }

    // 헤더 값이 null이면 Glide가 캐시 키를 만들다 죽으므로 쿠키가 있을 때만 넣는다
    private static GlideUrl createGlideUrl(String url, String cookie) {
        LazyHeaders.Builder builder = new LazyHeaders.Builder();

        if (cookie != null) {
            builder.addHeader("Cookie", cookie);
        }
        return new GlideUrl(url, builder.build());
    }

    @BindingAdapter("imageUrl")
    public static void loadImage(ImageView view, String url) {
        if (url != null && !url.isEmpty()) {
            Glide.with(view.getContext())
                    .load(url)
                    .apply(imageOptions(view))
                    .into(view);
        }
    }

    @BindingAdapter(value = {"memberImageUrl", "cookie"}, requireAll = false)
    public static void loadMemberImage(ImageView view, String url, String cookie) {
        if (url != null && !url.isEmpty()) {
            Glide.with(view.getContext())
                    .load(createGlideUrl(url, cookie))
                    .apply(new RequestOptions().centerCrop()
                            .error(R.drawable.user_image_view)
                            .skipMemoryCache(true)
                            .diskCacheStrategy(DiskCacheStrategy.NONE))
                    .into(view);
        }
    }

    /*Bitmap, 이미지 URL, YouTubeItem(썸네일)을 로드한다*/
    @BindingAdapter("image")
    public static void bindImage(ImageView view, Object image) {
        if (image != null) {
            Glide.with(view.getContext())
                    .load(image instanceof YouTubeItem ? ((YouTubeItem) image).thumbnail : image)
                    .apply(imageOptions(view))
                    .into(view);
        } else {
            Glide.with(view.getContext()).clear(view);
        }
    }

    @BindingAdapter("replyCount")
    public static void setReplyCount(TextView view, String replyCount) {
        int count = 0;

        try {
            count = replyCount != null ? Integer.parseInt(replyCount.trim()) : 0;
        } catch (NumberFormatException e) {
            Log.w("BindingAdapters", "댓글 수 형식 오류: " + replyCount);
        }
        view.setText(count > 0 ? "댓글 " + count : "댓글");
    }

    @BindingAdapter(value = {"userImageUrl", "cookie"}, requireAll = false)
    public static void loadUserImage(ImageView view, String url, String cookie) {
        if (url != null && !url.isEmpty()) {
            Glide.with(view.getContext())
                    .load(createGlideUrl(url, cookie))
                    .apply(new RequestOptions().circleCrop()
                            .error(R.drawable.user_image_view_circle)
                            .skipMemoryCache(true)
                            .diskCacheStrategy(DiskCacheStrategy.NONE))
                    .into(view);
        }
    }

    @BindingAdapter("userImageBitmap")
    public static void loadUserImage(ImageView view, Bitmap bitmap) {
        if (bitmap != null) {
            Glide.with(view.getContext())
                    .load(bitmap)
                    .apply(RequestOptions.errorOf(R.drawable.user_image_view_circle).circleCrop())
                    .into(view);
        }
    }

    @BindingAdapter("messageHeaderVisible")
    public static void setMessageHeaderVisible(ImageView view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
    }

    @BindingAdapter("messageSeparated")
    public static void setMessageSeparated(View view, boolean separated) {
        int verticalPadding = separated ? 10 : 0;

        view.setPadding(view.getPaddingLeft(), verticalPadding, view.getPaddingRight(), verticalPadding);
    }

    @BindingAdapter("onFocusChange")
    public static void focusChange(View view, View.OnFocusChangeListener onFocusChangeListener) {
        view.setOnFocusChangeListener(onFocusChangeListener);
    }

    @BindingAdapter("onRefresh")
    public static void refresh(SwipeRefreshLayout swipeRefreshLayout, SwipeRefreshLayout.OnRefreshListener onRefreshListener) {
        swipeRefreshLayout.setOnRefreshListener(onRefreshListener);
    }

    @BindingAdapter("onNavigationItemSelected")
    public static void setOnNavigationItemSelectedListener(NavigationBarView view, NavigationBarView.OnItemSelectedListener listener) {
        view.setOnItemSelectedListener(listener);
    }

    @BindingAdapter(value = {"spanCount", "spanSize"}, requireAll = true)
    public static void bindSpanCount(RecyclerView view, int spanCount, Function<Integer, Integer> spanSizeListener) {
        GridLayoutManager layoutManager = (GridLayoutManager) view.getLayoutManager();

        if (layoutManager != null) {
            layoutManager.setSpanCount(spanCount);
            layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
                @Override
                public int getSpanSize(int position) {
                    return (view.getAdapter() != null && position == view.getAdapter().getItemCount())
                            ? spanCount
                            : spanSizeListener.apply(position);
                }
            });
        }
        view.invalidateItemDecorations();
    }


    @BindingAdapter(value = {"verticalArrangement", "horizontalArrangement"}, requireAll = false)
    public static void setItemOffsets(RecyclerView view, float verticalArrangement, float horizontalArrangement) {
        RecyclerView.ItemDecoration oldDecoration = (RecyclerView.ItemDecoration) view.getTag(-1);

        if (oldDecoration != null) {
            view.removeItemDecoration(oldDecoration);
        }

        RecyclerView.ItemDecoration decoration = new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect, @NonNull View itemView, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                super.getItemOffsets(outRect, itemView, parent, state);
                int position = parent.getChildAdapterPosition(itemView);

                if (parent.getAdapter() != null && parent.getLayoutManager() instanceof GridLayoutManager && position != RecyclerView.NO_POSITION) {
                    int itemViewType = parent.getAdapter().getItemViewType(position);

                    if (itemViewType == TYPE_GROUP || itemViewType == TYPE_AD) {
                        int spanCount = ((GridLayoutManager) parent.getLayoutManager()).getSpanCount();
                        int vertical = dpToPx(parent, verticalArrangement);
                        int horizontal = dpToPx(parent, horizontalArrangement);
                        outRect.top = vertical;
                        outRect.bottom = vertical / 2;

                        if (position % spanCount == 0) {
                            outRect.left = horizontal / 2;
                            outRect.right = horizontal;
                        } else if (position % spanCount == 1) {
                            outRect.left = horizontal;
                            outRect.right = horizontal / 2;
                        } else {
                            outRect.left = horizontal / 2;
                            outRect.right = horizontal / 2;
                        }
                    }
                }
            }
        };

        view.addItemDecoration(decoration);
        view.setTag(-1, decoration);
    }

    private static int dpToPx(View view, float dp) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, view.getResources().getDisplayMetrics());
    }

    @BindingAdapter(value = {"imageList", "onImageClick", "youtube"}, requireAll = false)
    public static void bindImageList(LinearLayout view, List<String> list, Consumer<Integer> onImageClickListener, YouTubeItem youTubeItem) {
        view.removeAllViews();
        if (list != null) {
            view.removeAllViews();
            for (int i = 0; i < list.size(); i++) {
                int finalI = i;
                ImageView articleImage = new ImageView(view.getContext());

                articleImage.setAdjustViewBounds(true);
                articleImage.setPadding(0, 0, 0, 30);
                articleImage.setScaleType(ImageView.ScaleType.FIT_XY);
                articleImage.setOnClickListener(v -> onImageClickListener.accept(finalI));
                Glide.with(view)
                        .load(list.get(i))
                        .apply(imageOptions(articleImage))
                        .into(articleImage);
                view.addView(articleImage);
            }
        }
        if (youTubeItem != null) {
            LinearLayout youtubeContainer = new LinearLayout(view.getContext());
            YouTubePlayerView youTubePlayerView = new YouTubePlayerView(view.getContext());

            youTubePlayerView.initialize(API_KEY, new YouTubePlayer.OnInitializedListener() {
                @Override
                public void onInitializationSuccess(YouTubePlayer.Provider provider, YouTubePlayer youTubePlayer, boolean b) {
                    youTubePlayer.setPlayerStyle(YouTubePlayer.PlayerStyle.DEFAULT);
                    youTubePlayer.setShowFullscreenButton(true);
                    if (b) {
                        youTubePlayer.play();
                    } else {
                        try {
                            youTubePlayer.cueVideo(youTubeItem.videoId);
                        } catch (IllegalStateException e) {
                            youTubePlayerView.initialize(API_KEY, this);
                        }
                    }
                }

                @Override
                public void onInitializationFailure(YouTubePlayer.Provider provider, YouTubeInitializationResult youTubeInitializationResult) {
                    try {
                        if (youTubeInitializationResult.isUserRecoverableError())
                            youTubeInitializationResult.getErrorDialog((Activity) view.getContext(), 0).show();
                    } catch (Exception e) {
                        if (e.getMessage() != null) {
                            Log.e(ArticleActivity.class.getSimpleName(), e.getMessage());
                        }
                    }
                }
            });
            youtubeContainer.addView(youTubePlayerView);
            youtubeContainer.setPadding(0, 0, 0, 30);
            // 수정하면서 이미지를 빼면 저장된 위치가 이미지 수를 넘을 수 있다. -1은 맨 뒤를 뜻한다
            view.addView(youtubeContainer, youTubeItem.position > view.getChildCount() ? -1 : youTubeItem.position);
        }
    }

    @BindingAdapter(value = {"calendar", "scheduleList", "selectedDate"}, requireAll = false)
    public static void bindCalendar(ExtendedCalendarView view, Calendar calendar, List<Map<String, String>> scheduleList, String selectedDate) {
        view.setCalendar(calendar, scheduleList, selectedDate);
    }

    @BindingAdapter("onDayClick")
    public static void setOnDayClickListener(ExtendedCalendarView view, ExtendedCalendarView.OnDayClickListener listener) {
        view.setOnDayClickListener(listener);
    }

    @BindingAdapter(value = {"onPrevClick", "onNextClick"}, requireAll = false)
    public static void setOnCalendarClickListener(ExtendedCalendarView view, View.OnClickListener onPrevClickListener, View.OnClickListener onNextClickListener) {
        view.setOnMonthClickListener(onPrevClickListener, onNextClickListener);
    }

    @BindingAdapter(value = {"dayLine", "timeLine"})
    public static void setTimetable(TimetableView view, String[] dayLine, String[] timeLine) {
        if (dayLine != null && timeLine != null) {
            view.setTimetable(dayLine, timeLine);
        }
    }

    @BindingAdapter("timetableItems")
    public static void bindTimetableItems(TimetableView view, List<TimetableItem> timetableItems) {
        if (timetableItems != null) {
            view.submitList(timetableItems);
        }
    }

    @BindingAdapter("semesterTimetable")
    public static void bindSemesterTimetable(SemesterTimetableView view, List<List<String>> table) {
        if (table != null) {
            view.submitTable(table);
        }
    }

    /*본문 텍스트가 최대 줄수를 넘어가면 더보기 뷰를 보여준다*/
    @BindingAdapter("showWhenTruncated")
    public static void bindShowWhenTruncated(TextView view, TextView contentView) {
        contentView.post(new Runnable() {
            @Override
            public void run() {
                view.setVisibility(contentView.getVisibility() == View.VISIBLE && contentView.getLineCount() > contentView.getMaxLines() ? View.VISIBLE : View.GONE);
            }
        });
    }
}
