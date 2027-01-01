package com.hhp227.yu_minigroup.adapter;

import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager.widget.ViewPager;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.google.android.gms.ads.nativead.NativeAd;
import com.hhp227.yu_minigroup.R;
import com.hhp227.yu_minigroup.databinding.*;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.dto.RecentArticleItem;
import com.hhp227.yu_minigroup.ui.loopviewpager.LoopViewPager;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class GroupGridAdapter extends RecyclerView.Adapter {
    public static final int TYPE_TEXT = 0;

    public static final int TYPE_GROUP = 1;

    public static final int TYPE_AD = 2;

    public static final int TYPE_BANNER = 3;

    public static final int TYPE_VIEW_PAGER = 4;

    public static final int TYPE_FEED = 5;

    public static final int TYPE_RECOMMEND = 6;

    private static final String KEY_FEED = "새로운 소식", KEY_RECOMMEND = "추천 모임";

    private final List<Map.Entry<String, Object>> mCurrentList = new ArrayList<>();

    private final List<Map.Entry<String, GroupItem>> mPopularGroupItemList = new ArrayList<>();

    private BiConsumer<View, Integer> mOnItemClickListener;

    private NativeAd mNativeAd;

    private OnRecentArticleClickListener mOnRecentArticleClickListener;

    private OnRecommendGroupClickListener mOnRecommendGroupClickListener;

    private List<RecentArticleItem> mRecentArticleItemList;

    private List<Map.Entry<String, GroupItem>> mRecommendedGroupItemList;

    private LoopViewPager mLoopViewPager;

    private LoopPagerAdapter mLoopPagerAdapter;

    private View.OnClickListener mOnClickListener;

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        switch (viewType) {
            case TYPE_TEXT:
                return new HeaderHolder(GroupGridHeaderBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_GROUP:
                return new ItemHolder(GroupGridItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_AD:
                return new AdHolder(GroupGridAdBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_BANNER:
                return new BannerHolder(GroupGridNoItemBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_VIEW_PAGER:
                return new ViewPagerHolder(GroupGridViewPagerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_FEED:
                return new FeedHolder(GroupGridFeedBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            case TYPE_RECOMMEND:
                return new RecommendHolder(GroupGridRecommendBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }
        throw new NullPointerException();
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).bind((Map<String, String>) mCurrentList.get(position).getValue());
        } else if (holder instanceof ItemHolder) {
            ((ItemHolder) holder).bind((GroupItem) mCurrentList.get(position).getValue());
        } else if (holder instanceof AdHolder) {
            ((AdHolder) holder).bind(mNativeAd);
        } else if (holder instanceof BannerHolder) {
            mLoopPagerAdapter = new LoopPagerAdapter(Stream.<String>builder().add("메인").add("이미지1").add("이미지2").build().collect(Collectors.toList()));//
            mLoopViewPager = ((BannerHolder) holder).mBinding.lvpThemeSliderPager;

            mLoopPagerAdapter.setOnClickListener(mOnClickListener);
            mLoopViewPager.setAdapter(mLoopPagerAdapter);
            ((BannerHolder) holder).bind();
        } else if (holder instanceof ViewPagerHolder) {
            ((ViewPagerHolder) holder).bind((List<Map.Entry<String, GroupItem>>) mCurrentList.get(position).getValue());
        } else if (holder instanceof FeedHolder) {
            ((FeedHolder) holder).bind(mRecentArticleItemList);
        } else if (holder instanceof RecommendHolder) {
            ((RecommendHolder) holder).bind(mRecommendedGroupItemList);
        }
    }

    @Override
    public int getItemCount() {
        return mCurrentList.size();
    }

    @Override
    public int getItemViewType(int position) {
        return mCurrentList.get(position).getValue() instanceof Map ? TYPE_TEXT
                : mCurrentList.get(position).getValue() instanceof GroupItem ? TYPE_GROUP
                : mCurrentList.get(position).getValue() instanceof String && mCurrentList.get(position).getValue().equals("광고") ? TYPE_AD
                : mCurrentList.get(position).getValue() instanceof String && mCurrentList.get(position).getValue().equals("없음") ? TYPE_BANNER
                : mCurrentList.get(position).getValue() instanceof List ? TYPE_VIEW_PAGER
                : KEY_FEED.equals(mCurrentList.get(position).getValue()) ? TYPE_FEED
                : KEY_RECOMMEND.equals(mCurrentList.get(position).getValue()) ? TYPE_RECOMMEND
                : -1;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    public List<Map.Entry<String, Object>> getCurrentList() {
        return mCurrentList;
    }

    public void submitList(List<Map.Entry<String, Object>> groupItemList) {
        mCurrentList.clear();
        mCurrentList.addAll(groupItemList);
        insertAdvertisement();
        notifyDataSetChanged();
    }

    public void submitPopularGroupList(List<Map.Entry<String, GroupItem>> groupItemList) {
        mPopularGroupItemList.clear();
        if (groupItemList != null) {
            mPopularGroupItemList.addAll(groupItemList);
        }
        for (int i = 0; i < mCurrentList.size(); i++) {
            if ("뷰페이져".equals(mCurrentList.get(i).getKey())) {
                mCurrentList.set(i, new AbstractMap.SimpleEntry<String, Object>("뷰페이져", new ArrayList<>(mPopularGroupItemList)));
                break;
            }
        }
        notifyDataSetChanged();
    }

    public void submitRecentArticleList(List<RecentArticleItem> recentArticleItemList) {
        mRecentArticleItemList = recentArticleItemList;
        notifySectionChanged(KEY_FEED);
    }

    public void submitRecommendedGroupList(List<Map.Entry<String, GroupItem>> groupItemList) {
        mRecommendedGroupItemList = groupItemList;
        notifySectionChanged(KEY_RECOMMEND);
    }

    // 전체를 갱신하면 광고까지 다시 불러오므로 해당 섹션만 갱신한다
    private void notifySectionChanged(String key) {
        for (int i = 0; i < mCurrentList.size(); i++) {
            if (key.equals(mCurrentList.get(i).getKey())) {
                notifyItemChanged(i);
                break;
            }
        }
    }

    public void submitNativeAd(NativeAd nativeAd) {
        mNativeAd = nativeAd;

        for (int i = 0; i < mCurrentList.size(); i++) {
            if (getItemViewType(i) == TYPE_AD) {
                notifyItemChanged(i);
                break;
            }
        }
    }

    public boolean hasAdvertisement() {
        for (int i = 0; i < mCurrentList.size(); i++) {
            if (getItemViewType(i) == TYPE_AD) {
                return true;
            }
        }
        return false;
    }

    private void insertAdvertisement() {
        Map<String, String> headerMap = new HashMap<>();

        if (!mCurrentList.isEmpty()) {
            headerMap.put("text", "가입중인 그룹");
            mCurrentList.add(0, new AbstractMap.SimpleEntry<>("가입중인 그룹", headerMap));
            if (mCurrentList.size() % 2 == 0) {
                mCurrentList.add(new AbstractMap.SimpleEntry<>("광고", "광고"));
            }
            mCurrentList.add(new AbstractMap.SimpleEntry<>(KEY_FEED, KEY_FEED));
            mCurrentList.add(new AbstractMap.SimpleEntry<>(KEY_RECOMMEND, KEY_RECOMMEND));
        } else {
            mCurrentList.add(new AbstractMap.SimpleEntry<>("없음", "없음"));
            headerMap.put("text", "인기 모임");
            mCurrentList.add(new AbstractMap.SimpleEntry<>("인기 모임", headerMap));
            mCurrentList.add(new AbstractMap.SimpleEntry<String, Object>("뷰페이져", new ArrayList<>(mPopularGroupItemList)));
        }
    }

    public void setOnItemClickListener(BiConsumer<View, Integer> onItemClickListener) {
        this.mOnItemClickListener = onItemClickListener;
    }

    public void setOnRecentArticleClickListener(OnRecentArticleClickListener onRecentArticleClickListener) {
        this.mOnRecentArticleClickListener = onRecentArticleClickListener;
    }

    public void setOnRecommendGroupClickListener(OnRecommendGroupClickListener onRecommendGroupClickListener) {
        this.mOnRecommendGroupClickListener = onRecommendGroupClickListener;
    }

    public void setOnClickListener(View.OnClickListener onClickListener) {
        this.mOnClickListener = onClickListener;
    }

    public String getKey(int position) {
        return mCurrentList.get(position).getKey();
    }

    public void moveSliderPager() {
        if (mLoopViewPager == null || mLoopPagerAdapter.getCount() <= 0) {
            return;
        }

        LoopViewPager loopViewPager = mLoopViewPager;
        loopViewPager.setCurrentItem(loopViewPager.getCurrentItem() + 1);
    }

    public static class HeaderHolder extends RecyclerView.ViewHolder {
        private final GroupGridHeaderBinding mBinding;

        HeaderHolder(@NonNull GroupGridHeaderBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind(Map<String, String> map) {
            mBinding.setText(map.get("text"));
            mBinding.executePendingBindings();
        }
    }

    public class ItemHolder extends RecyclerView.ViewHolder {
        private final GroupGridItemBinding mBinding;

        ItemHolder(GroupGridItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;

            mBinding.rlGroup.setOnClickListener(v -> {
                if (mOnItemClickListener != null)
                    mOnItemClickListener.accept(v, getAdapterPosition());
            });
        }

        public void bind(GroupItem groupItem) {
            mBinding.setGroupItem(groupItem);
            mBinding.executePendingBindings();
        }
    }

    public static class AdHolder extends RecyclerView.ViewHolder {
        private final GroupGridAdBinding mBinding;

        private NativeAd mBoundAd;

        AdHolder(GroupGridAdBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;

            mBinding.adMedia.setImageScaleType(ImageView.ScaleType.CENTER_CROP);
            mBinding.unav.setMediaView(mBinding.adMedia);
            mBinding.unav.setHeadlineView(mBinding.adHeadline);
            mBinding.unav.setBodyView(mBinding.adBody);
            mBinding.unav.setAdvertiserView(mBinding.adAdvertiser);
        }

        // 광고가 없으면(불러오는 중이거나 실패) 그룹이 홀수여도 줄이 채워지도록 안내 문구가 있는 광고 칸을 보여준다
        private void bind(NativeAd nativeAd) {
            if (!(nativeAd == null || nativeAd == mBoundAd)) {
                mBoundAd = nativeAd;

                mBinding.adHeadline.setText(nativeAd.getHeadline());
                mBinding.adMedia.setMediaContent(nativeAd.getMediaContent());
                mBinding.adBody.setText(nativeAd.getBody());
                mBinding.adBody.setVisibility(nativeAd.getBody() != null ? View.VISIBLE : View.INVISIBLE);
                mBinding.adAdvertiser.setText(nativeAd.getAdvertiser());
                mBinding.adAdvertiser.setVisibility(nativeAd.getAdvertiser() != null ? View.VISIBLE : View.GONE);
                mBinding.unav.setNativeAd(nativeAd);
                mBinding.unav.setVisibility(View.VISIBLE);
                mBinding.adPlaceholder.setVisibility(View.GONE);
            }
        }
    }

    public static class BannerHolder extends RecyclerView.ViewHolder {
        private final GroupGridNoItemBinding mBinding;

        BannerHolder(GroupGridNoItemBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind() {
            mBinding.cpiThemeSliderIndicator.setViewPager(mBinding.lvpThemeSliderPager);
        }
    }

    /**
     * 인기 모임과 추천 모임이 같은 모양의 카드 페이저를 쓰고, 카드를 누르면 같은 리스너로 알린다.
     */
    private void bindGroupPager(ViewPager viewPager, List<Map.Entry<String, GroupItem>> entryList) {
        List<GroupItem> groupItemList = new ArrayList<>();

        for (Map.Entry<String, GroupItem> entry : entryList) {
            groupItemList.add(entry.getValue());
        }
        setupGroupPager(viewPager, groupItemList, position -> {
            if (mOnRecommendGroupClickListener != null) {
                Map.Entry<String, GroupItem> entry = entryList.get(position);

                mOnRecommendGroupClickListener.onRecommendGroupClick(entry.getKey(), entry.getValue());
            }
        });
    }

    private static void setupGroupPager(ViewPager viewPager, List<GroupItem> groupItemList, GroupPagerAdapter.OnItemClickListener onItemClickListener) {
        final int margin = 120;
        final GroupPagerAdapter groupPagerAdapter = new GroupPagerAdapter(groupItemList, onItemClickListener);

        viewPager.setAdapter(groupPagerAdapter);
        viewPager.setClipToPadding(false);
        viewPager.setPadding(margin, 0, margin, 0);
        viewPager.setPageTransformer(false, (page, position) -> {
            if (viewPager.getCurrentItem() == 0) {
                page.setTranslationX(-(margin * 3) / 4);
            } else if (viewPager.getCurrentItem() == groupPagerAdapter.getCount() - 1) {
                page.setTranslationX(margin * 3 / 4);
            } else {
                page.setTranslationX(-((margin / 2) + (margin / 8)));
            }
        });
        viewPager.setPageMargin(margin / 4);
    }

    public class ViewPagerHolder extends RecyclerView.ViewHolder {
        private final GroupGridViewPagerBinding mBinding;

        ViewPagerHolder(GroupGridViewPagerBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        public void bind(List<Map.Entry<String, GroupItem>> groupItemList) {
            bindGroupPager(mBinding.viewPager, groupItemList);
            mBinding.pbGroup.setVisibility(View.GONE);
        }
    }

    public class FeedHolder extends RecyclerView.ViewHolder {
        private final GroupGridFeedBinding mBinding;

        FeedHolder(GroupGridFeedBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        private void bind(List<RecentArticleItem> recentArticleItemList) {
            boolean isVisible = recentArticleItemList != null && !recentArticleItemList.isEmpty();

            mBinding.llSection.setVisibility(isVisible ? View.VISIBLE : View.GONE);
            mBinding.llArticle.removeAllViews();
            if (isVisible) {
                for (int i = 0; i < recentArticleItemList.size(); i++) {
                    RecentArticleItem item = recentArticleItemList.get(i);
                    RecentArticleItemBinding binding = RecentArticleItemBinding.inflate(LayoutInflater.from(itemView.getContext()), mBinding.llArticle, true);
                    Object thumbnail = getThumbnail(item.getArticle());

                    binding.setItem(item);
                    binding.setLast(i == recentArticleItemList.size() - 1);
                    binding.executePendingBindings();
                    if (thumbnail != null) {
                        binding.ivThumbnail.setVisibility(View.VISIBLE);
                        BindingAdapters.bindImage(binding.ivThumbnail, thumbnail);
                    }
                    binding.getRoot().setOnClickListener(v -> {
                        if (mOnRecentArticleClickListener != null) {
                            mOnRecentArticleClickListener.onRecentArticleClick(item);
                        }
                    });
                }
            }
        }

        // 게시글 목록과 같이 유튜브 썸네일을 첫 이미지보다 우선한다
        private Object getThumbnail(ArticleItem articleItem) {
            return articleItem.getYoutube() != null ? articleItem.getYoutube()
                    : articleItem.getImages() != null && !articleItem.getImages().isEmpty() ? articleItem.getImages().get(0)
                    : null;
        }
    }

    public class RecommendHolder extends RecyclerView.ViewHolder {
        private final GroupGridRecommendBinding mBinding;

        RecommendHolder(GroupGridRecommendBinding binding) {
            super(binding.getRoot());
            this.mBinding = binding;
        }

        private void bind(List<Map.Entry<String, GroupItem>> groupItemList) {
            boolean isVisible = groupItemList != null && !groupItemList.isEmpty();

            mBinding.llSection.setVisibility(isVisible ? View.VISIBLE : View.GONE);
            if (isVisible) {
                mBinding.tvRecommendMore.setOnClickListener(mOnClickListener);
                bindGroupPager(mBinding.vpRecommend, groupItemList);
            }
        }
    }

    public interface OnRecentArticleClickListener {
        void onRecentArticleClick(RecentArticleItem item);
    }

    public interface OnRecommendGroupClickListener {
        void onRecommendGroupClick(String key, GroupItem groupItem);
    }
}
