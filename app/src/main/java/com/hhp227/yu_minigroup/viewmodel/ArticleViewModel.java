package com.hhp227.yu_minigroup.viewmodel;

import android.webkit.CookieManager;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.hhp227.yu_minigroup.app.AppController;
import com.hhp227.yu_minigroup.app.EndPoint;
import com.hhp227.yu_minigroup.data.ArticleRepository;
import com.hhp227.yu_minigroup.data.ReplyRepository;
import com.hhp227.yu_minigroup.data.UserRepository;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.PollItem;
import com.hhp227.yu_minigroup.dto.ReplyItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.PreferenceManager;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class ArticleViewModel extends ViewModel {
    public Boolean mIsAuthorized;

    public final Integer mPosition;

    public final String mGroupId, mGroupName, mGroupImage, mGroupKey, mArticleKey;

    public final MutableLiveData<String> reply = new MutableLiveData<>("");

    private static final String UPDATE_ARTICLE_STATE = "updateArticleState", ARTICLE = "article", LOADING = "loading", SUCCESS = "success", MESSAGE = "message", REPLY_ERROR = "replyError";

    private final MutableLiveData<List<Map.Entry<String, ReplyItem>>> mReplyItemList = new MutableLiveData<>(Collections.emptyList());

    private final MutableLiveData<PollItem> mPoll = new MutableLiveData<>();

    private final MutableLiveData<Boolean> mVoteFailed = new MutableLiveData<>(false);

    private final MutableLiveData<Map.Entry<String, List<String>>> mVoters = new MutableLiveData<>();

    private final CookieManager mCookieManager = AppController.getInstance().getCookieManager();

    private final PreferenceManager mPreferenceManager = AppController.getInstance().getPreferenceManager();

    private final SavedStateHandle mSavedStateHandle;

    private final ArticleRepository mArticleRepository;

    private final ReplyRepository mReplyRepository;

    private final UserRepository mUserRepository;

    public ArticleViewModel(SavedStateHandle savedStateHandle, ArticleRepository articleRepository, ReplyRepository replyRepository, UserRepository userRepository) {
        mArticleRepository = articleRepository;
        mReplyRepository = replyRepository;
        mUserRepository = userRepository;
        mSavedStateHandle = savedStateHandle;
        mGroupId = savedStateHandle.get("grp_id");
        mGroupName = savedStateHandle.get("grp_nm");
        mGroupImage = savedStateHandle.get("grp_img");
        mGroupKey = savedStateHandle.get("grp_key");
        mArticleKey = savedStateHandle.get("artl_key");
        mPosition = savedStateHandle.get("position");
        mIsAuthorized = savedStateHandle.get("auth");

        fetchArticleData(false);
        setArticle(new ArticleItem("", "", "", "", Collections.emptyList(), null, "", false, 0));
        observePoll();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        mArticleRepository.removePollListener();
    }

    public LiveData<PollItem> getPoll() {
        return mPoll;
    }

    public LiveData<Boolean> isVoteFailed() {
        return mVoteFailed;
    }

    // 항목 이름과 그 항목에 투표한 사람들의 이름
    public LiveData<Map.Entry<String, List<String>>> getVoters() {
        return mVoters;
    }

    public void clearVoters() {
        mVoters.setValue(null);
    }

    public void setLoading(boolean bool) {
        mSavedStateHandle.set(LOADING, bool);
    }

    public LiveData<Boolean> isLoading() {
        return mSavedStateHandle.getLiveData(LOADING);
    }

    public LiveData<List<Map.Entry<String, ReplyItem>>> getReplyItemList() {
        return mReplyItemList;
    }

    public void setSuccess(boolean bool) {
        mSavedStateHandle.set(SUCCESS, bool);
    }

    public LiveData<Boolean> isSuccess() {
        return mSavedStateHandle.getLiveData(SUCCESS);
    }

    public void setMessage(String message) {
        mSavedStateHandle.set(MESSAGE, message);
    }

    public LiveData<String> getMessage() {
        return mSavedStateHandle.getLiveData(MESSAGE);
    }

    public void setReplyError(String text) {
        mSavedStateHandle.set(REPLY_ERROR, text);
    }

    public LiveData<String> getReplyError() {
        return mSavedStateHandle.getLiveData(REPLY_ERROR);
    }

    public String getCookie() {
        return mCookieManager.getCookie(EndPoint.LOGIN);
    }

    public void setArticleUpdated(boolean bool) {
        mSavedStateHandle.set(UPDATE_ARTICLE_STATE, bool);
    }

    public LiveData<Boolean> isArticleUpdated() {
        return mSavedStateHandle.getLiveData(UPDATE_ARTICLE_STATE);
    }

    public void setArticle(ArticleItem articleItem) {
        mSavedStateHandle.set(ARTICLE, articleItem);
    }

    public LiveData<ArticleItem> getArticle() {
        return mSavedStateHandle.getLiveData(ARTICLE);
    }

    public void setScrollToLastState(boolean bool) {
        mSavedStateHandle.set("isbottom", bool);
    }

    public LiveData<Boolean> getScrollToLastState() {
        return mSavedStateHandle.getLiveData("isbottom");
    }

    public User getUser() {
        return mPreferenceManager.getUser();
    }

    public void actionSend(String text) {
        if (!text.isEmpty()) {
            setLoading(true);
            reply.postValue("");
            mReplyRepository.addReply(mPreferenceManager.getUser(), text, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    if (data instanceof Boolean) {
                        refreshReply();

                        // 전송할때마다 리스트뷰 아래로
                        setScrollToLastState(true);
                    }
                }

                @Override
                public void onFailure(Throwable throwable) {
                    setLoading(false);
                    setMessage(throwable.getMessage());
                }

                @Override
                public void onLoading() {
                    setLoading(true);
                }
            });
        } else {
            setReplyError("댓글을 입력하세요.");
        }
    }

    public void vote(Integer optionIndex) {
        PollItem pollItem = mPoll.getValue();

        if (pollItem != null) {
            mArticleRepository.vote(mArticleKey, getUser().getUid(), pollItem.getCreatedAt(), optionIndex, new Callback() {
                @Override
                public <T> void onSuccess(T data) {
                    setArticleUpdated(true); // 목록으로 돌아가면 참여 인원이 맞도록 결과에 담는다
                    setMessage(data != null ? "투표했습니다." : "투표를 취소했습니다.");
                }

                @Override
                public void onFailure(Throwable throwable) {
                    mVoteFailed.postValue(true);
                    setMessage(throwable.getMessage());
                }

                @Override
                public void onLoading() {}
            });
        }
    }

    public void fetchVoters(int optionIndex) {
        PollItem pollItem = mPoll.getValue();

        if (pollItem != null && !pollItem.isAnonymous() && optionIndex < pollItem.optionCount()) {
            List<String> uidList = pollItem.voters(optionIndex);
            List<String> nameList = new ArrayList<>();
            AtomicInteger remaining = new AtomicInteger(uidList.size());

            for (String uid : uidList) {
                mUserRepository.getUserName(uid, new Callback() {
                    @Override
                    public <T> void onSuccess(T data) {
                        complete((String) data);
                    }

                    @Override
                    public void onFailure(Throwable throwable) {
                        complete(null);
                    }

                    @Override
                    public void onLoading() {}

                    private void complete(String name) {
                        nameList.add(name != null && !name.isEmpty() ? name : "알 수 없음");
                        if (remaining.decrementAndGet() == 0) {
                            Collections.sort(nameList);
                            mVoters.postValue(new AbstractMap.SimpleEntry<>(pollItem.getOptions().get(optionIndex), nameList));
                        }
                    }
                });
            }
        }
    }

    private void observePoll() {
        mArticleRepository.setPollListener(mArticleKey, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                mPoll.postValue((PollItem) data);
            }

            @Override
            public void onFailure(Throwable throwable) {
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {}
        });
    }

    public void deleteArticle() {
        mArticleRepository.removeArticle(mArticleKey, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                setLoading(false);
                setSuccess(true);
                setMessage("삭제완료");
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setLoading(true);
            }
        });
    }

    public void deleteReply(String replyKey) {
        mReplyRepository.removeReply(replyKey, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                refreshReply();
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setLoading(true);
            }
        });
    }

    public void refresh() {
        fetchArticleData(true);
    }

    public void refreshReply() {
        fetchReplyData();
    }

    private void fetchArticleData(boolean isUpdated) {
        mArticleRepository.getArticleData(mArticleKey, new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                ArticleItem articleItem = (ArticleItem) data;

                setLoading(false);
                setArticle(articleItem);
                if (isUpdated) setArticleUpdated(true);
                refreshReply();
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {
                setLoading(true);
            }
        });
    }

    private void fetchReplyData() {
        mReplyRepository.getReplyList(new Callback() {
            @Override
            public <T> void onSuccess(T data) {
                List<Map.Entry<String, ReplyItem>> replyItemList = (List<Map.Entry<String, ReplyItem>>) data;
                ArticleItem articleItem = getArticle().getValue();

                setLoading(false);
                mReplyItemList.postValue(replyItemList);
                // 댓글을 달거나 지운 뒤 목록으로 돌아가면 댓글 수가 맞도록 결과(cmmt_cnt)에 담는다.
                // setArticle로 다시 넣으면 본문이 다시 그려지므로 같은 객체의 값만 바꾼다.
                if (articleItem != null) {
                    articleItem.setReplyCount(String.valueOf(replyItemList.size()));
                    setArticleUpdated(true);
                }
            }

            @Override
            public void onFailure(Throwable throwable) {
                setLoading(false);
                setMessage(throwable.getMessage());
            }

            @Override
            public void onLoading() {}
        });
    }
}