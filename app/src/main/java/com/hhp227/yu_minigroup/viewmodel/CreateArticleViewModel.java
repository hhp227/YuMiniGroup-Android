package com.hhp227.yu_minigroup.viewmodel;

import android.graphics.Bitmap;
import android.text.Spannable;
import android.text.TextUtils;
import android.webkit.CookieManager;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.ArticleRepository;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.PollItem;
import com.hhp227.yu_minigroup.dto.YouTubeItem;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.*;

public class CreateArticleViewModel extends ViewModel {
    private static final String PROGRESS = "progress", ARTICLE_KEY = "article", MESSAGE = "message";

    private final MutableLiveData<List<Object>> mContentList = new MutableLiveData<>();

    private List<String> mImageList;

    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final String mArticleKey;

    private final SavedStateHandle mSavedStateHandle;

    private final ArticleRepository articleRepository;

    public CreateArticleViewModel(SavedStateHandle savedStateHandle, ArticleRepository articleRepository) {
        this.articleRepository = articleRepository;
        mSavedStateHandle = savedStateHandle;
        mArticleKey = savedStateHandle.get("artl_key");
        mImageList = savedStateHandle.get("img");
        String title = mSavedStateHandle.get("sbjt");
        String content = mSavedStateHandle.get("txt");
        YouTubeItem youTubeItem = mSavedStateHandle.get("vid");
        PollItem pollItem = mSavedStateHandle.get("poll");

        setContentList(new ArrayList<Object>() {
            {
                add(new HashMap<String, MutableLiveData<String>>() {
                    {
                        put("title", new MutableLiveData<>(title != null ? title : ""));
                        put("content", new MutableLiveData<>(content != null ? content : ""));
                    }
                });
                if (mImageList != null && !mImageList.isEmpty()) {
                    addAll(mImageList);
                }
                if (youTubeItem != null) {
                    // position은 영상 앞에 놓인 이미지 수 (맨 앞은 제목/본문). 값이 없거나(-1) 이미지 수를 넘으면 맨 뒤에 둔다
                    if (youTubeItem.position > -1 && youTubeItem.position + 1 <= size()) {
                        add(youTubeItem.position + 1, youTubeItem);
                    } else {
                        add(youTubeItem);
                    }
                }
                if (pollItem != null) {
                    add(pollItem);
                }
            }
        });
    }

    public void setContentList(List<Object> contentList) {
        mContentList.postValue(contentList);
    }

    public LiveData<List<Object>> getContentList() {
        return mContentList;
    }

    public void setProgress(int progress) {
        mSavedStateHandle.set(PROGRESS, progress);
    }

    public LiveData<Integer> getProgress() {
        return mSavedStateHandle.getLiveData(PROGRESS);
    }

    public void setArticleKey(String key) {
        mSavedStateHandle.set(ARTICLE_KEY, key);
    }

    public LiveData<String> getArticleKey() {
        return mSavedStateHandle.getLiveData(ARTICLE_KEY);
    }

    public void setMessage(String message) {
        mSavedStateHandle.set(MESSAGE, message);
    }

    public LiveData<String> getMessage() {
        return mSavedStateHandle.getLiveData(MESSAGE);
    }

    public YouTubeItem getYouTubeItem() {
        List<Object> list = mContentList.getValue();

        if (list != null) {
            for (Object item : list) {
                if (item instanceof YouTubeItem) {
                    return (YouTubeItem) item;
                }
            }
        }
        return null;
    }

    public boolean hasYoutubeItem() {
        return getYouTubeItem() != null;
    }

    public PollItem getPollItem() {
        List<Object> list = mContentList.getValue();

        if (list != null) {
            for (Object item : list) {
                if (item instanceof PollItem) {
                    return (PollItem) item;
                }
            }
        }
        return null;
    }

    // 투표는 글에 하나만 첨부하므로 이미 있으면 그 자리에서 바꾼다
    public void setPollItem(PollItem pollItem) {
        List<Object> contentList = new ArrayList<>(Objects.requireNonNull(mContentList.getValue()));
        int position = contentList.indexOf(getPollItem());

        if (position > -1) {
            contentList.set(position, pollItem);
        } else {
            contentList.add(pollItem);
        }
        setContentList(contentList);
    }

    public <T> void addItem(T content) {
        setContentList(
                new ArrayList<Object>() {
                    {
                        addAll(Objects.requireNonNull(mContentList.getValue()));
                        add(content);
                    }
                }
        );
    }

    public <T> void addItem(int position, T content) {
        setContentList(
                new ArrayList<Object>() {
                    {
                        addAll(Objects.requireNonNull(mContentList.getValue()));
                        add(position, content);
                    }
                }
        );
    }

    public void removeItem(int position) {
        setContentList(
                new ArrayList<Object>() {
                    {
                        addAll(Objects.requireNonNull(mContentList.getValue()));
                        remove(position);
                    }
                }
        );
    }

    public void actionSend(Spannable spannableTitle, Spannable spannableContent, List<Object> contentList) {
        String title = spannableTitle.toString();
        String content = spannableContent.toString();

        if (!title.isEmpty() && !(TextUtils.isEmpty(content) && contentList.size() < 2)) {
            mImageList = new ArrayList<>();

            setProgress(0);
            if (contentList.size() > 1) {
                int position = 1;

                itemTypeCheck(position, spannableTitle, spannableContent, contentList);
            } else {
                typeCheck(title, content);
            }
        } else {
            setMessage((title.isEmpty() ? "제목" : "내용") + "을 입력하세요.");
        }
    }

    private void typeCheck(String title, String content) {
        if (((int) mSavedStateHandle.get("type")) == 0) {
            actionCreate(title, content);
        } else {
            actionUpdate(title, content);
        }
    }

    private void actionCreate(final String title, final String content) {
        articleRepository.addArticle(mPreferenceManager.getUser(), title, content, mImageList, getYouTubeItem(), getPollItem(), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                setProgress(-1);
                setArticleKey((String) data);
                setMessage("전송완료");
            }

            @Override
            public void onFailure(Throwable throwable) {
                setProgress(-1);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setProgress(0);
            }
        });
    }

    private void actionUpdate(final String title, final String content) {
        articleRepository.setArticle(mArticleKey, title, content, mImageList, getYouTubeItem(), getPollItem(), new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                if (data != null) {
                    ArticleItem articleItem = (ArticleItem) data;

                    setProgress(-1);
                    setArticleKey(mArticleKey);
                    setMessage("수정완료");
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                setProgress(-1);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setProgress(0);
            }
        });
    }

    private void uploadImage(final Spannable title, final Spannable content, final List<Object> contentList, final int position, final Bitmap bitmap) {
        articleRepository.addArticleImage(mCookieManager.getCookie(EndPoint.LOGIN), bitmap, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                uploadProcess(title, content, contentList, position, (String) data, true);
            }

            @Override
            public void onFailure(Throwable throwable) {
                setProgress(-1);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setProgress(0);
            }
        });
    }

    private void uploadProcess(Spannable spannableTitle, Spannable spannableContent, List<Object> contentList, int position, String imageUrl, boolean isImage) {
        if (isImage)
            mImageList.add(imageUrl);
        setProgress((int) ((double) (position) / (contentList.size() - 1) * 100));
        try {
            if (position < contentList.size() - 1) {
                position++;
                Thread.sleep(isImage ? 700 : 0);

                // 분기
                itemTypeCheck(position, spannableTitle, spannableContent, contentList);
            } else {
                String title = spannableTitle.toString();
                String content = spannableContent.toString();

                typeCheck(title, content);
            }
        } catch (Exception e) {
            e.printStackTrace();
            setProgress(-1);
            setMessage("이미지 업로드 실패: " + e.getMessage());
        }
    }

    private void itemTypeCheck(int position, Spannable spannableTitle, Spannable spannableContent, List<Object> contentList) {
        if (contentList.get(position) instanceof Bitmap) {
            Bitmap bitmap = (Bitmap) contentList.get(position);

            uploadImage(spannableTitle, spannableContent, contentList, position, bitmap);
        } else if (contentList.get(position) instanceof String) {
            String imageSrc = (String) contentList.get(position);

            uploadProcess(spannableTitle, spannableContent, contentList, position, imageSrc, true);
        } else if (contentList.get(position) instanceof YouTubeItem) {
            YouTubeItem youTubeItem = (YouTubeItem) contentList.get(position);

            youTubeItem.position = mImageList.size(); // 앞에서부터 처리하므로 지금까지 담긴 이미지 수가 곧 영상의 위치다
            uploadProcess(spannableTitle, spannableContent, contentList, position, null, false);
        } else if (contentList.get(position) instanceof PollItem) {
            uploadProcess(spannableTitle, spannableContent, contentList, position, null, false);
        }
    }
}
