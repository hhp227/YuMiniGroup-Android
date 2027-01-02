package com.hhp227.yu_minigroup.data.remote;

import android.graphics.Bitmap;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseException;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Query;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.hhp227.yu_minigroup.dto.ArticleItem;
import com.hhp227.yu_minigroup.dto.GroupItem;
import com.hhp227.yu_minigroup.dto.PollItem;
import com.hhp227.yu_minigroup.dto.RecentArticleItem;
import com.hhp227.yu_minigroup.dto.User;
import com.hhp227.yu_minigroup.dto.YouTubeItem;
import com.hhp227.yu_minigroup.helper.Callback;
import com.hhp227.yu_minigroup.helper.StorageCleaner;

import java.io.ByteArrayOutputStream;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class ArticleRemoteDataSource {
    private final String mGroupId, mGroupKey;

    private String mLastKey = null; // 마지막으로 가져온 데이터의 키

    private boolean mStopRequestMore = false;

    private DatabaseReference mPollReference;

    private ValueEventListener mPollListener;

    public ArticleRemoteDataSource(String groupId, String key) {
        this.mGroupId = groupId;
        this.mGroupKey = key;
    }

    public boolean isStopRequestMore() {
        return mStopRequestMore;
    }

    public void setLastKey(String lastKey) {
        this.mLastKey = lastKey;
    }

    public void getArticleList(String cookie, int limit, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Articles");
        Query query = databaseReference.child(mGroupKey).orderByKey().limitToLast(limit);

        if (mLastKey != null) {
            query = query.endBefore(mLastKey);
        }
        callback.onLoading();
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                String newLastKey = null;
                List<Map.Entry<String, ArticleItem>> articleItemList = new ArrayList<>();

                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    String key = snapshot.getKey();
                    ArticleItem value = snapshot.getValue(ArticleItem.class);

                    if (articleItemList.isEmpty()) {
                        newLastKey = key; // 마지막 키 저장
                    }
                    if (value != null) {
                        articleItemList.add(0, new AbstractMap.SimpleEntry<>(key, value));
                    }
                }
                if (newLastKey == null) {
                    mStopRequestMore = true;
                }
                mLastKey = newLastKey; // 다음 페이지 요청을 위해 키 업데이트
                fetchReplyCounts(articleItemList, () -> callback.onSuccess(articleItemList));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
                Log.e("파이어베이스", databaseError.getMessage());
            }
        });
    }

    /**
     * 가입한 그룹들의 최근 글을 모아 최신순으로 limit개만 돌려준다.
     * 최신 글이 한 그룹에 몰려 있을 수 있으므로 그룹마다 limit개씩 읽는다.
     * 모든 그룹의 조회가 끝난 뒤 한 번만 콜백하고, 일부 그룹만 실패하면 읽은 만큼 보여준다.
     */
    public void getRecentArticleList(List<Map.Entry<String, Object>> groupItemList, int limit, Callback callback) {
        callback.onLoading();
        if (!groupItemList.isEmpty()) {
            DatabaseReference articlesReference = FirebaseDatabase.getInstance().getReference("Articles");
            List<RecentArticleItem> recentArticleItemList = new ArrayList<>();
            AtomicInteger remaining = new AtomicInteger(groupItemList.size());
            AtomicInteger failed = new AtomicInteger();

            for (Map.Entry<String, Object> entry : groupItemList) {
                articlesReference.child(entry.getKey()).orderByKey().limitToLast(limit).addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                        for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                            try {
                                ArticleItem value = snapshot.getValue(ArticleItem.class);

                                if (value != null) {
                                    recentArticleItemList.add(new RecentArticleItem(entry.getKey(), (GroupItem) entry.getValue(), snapshot.getKey(), value));
                                }
                            } catch (DatabaseException e) {
                                Log.e("파이어베이스", "게시글 형식 오류: " + snapshot.getKey(), e); // 글 하나 때문에 첫 화면이 죽지 않도록 건너뛴다
                            }
                        }
                        complete(null);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError databaseError) {
                        failed.incrementAndGet();
                        complete(databaseError);
                    }

                    private void complete(DatabaseError databaseError) {
                        if (remaining.decrementAndGet() == 0) {
                            if (failed.get() == groupItemList.size() && databaseError != null) {
                                callback.onFailure(databaseError.toException());
                            } else {
                                Collections.sort(recentArticleItemList, (o1, o2) -> Long.compare(o2.getArticle().getTimestamp(), o1.getArticle().getTimestamp()));
                                // 댓글 수는 화면에 보일 글만 센다
                                List<RecentArticleItem> latestItemList = new ArrayList<>(recentArticleItemList.subList(0, Math.min(limit, recentArticleItemList.size())));
                                List<Map.Entry<String, ArticleItem>> articleItemList = new ArrayList<>();

                                for (RecentArticleItem item : latestItemList) {
                                    articleItemList.add(new AbstractMap.SimpleEntry<>(item.getArticleKey(), item.getArticle()));
                                }
                                fetchReplyCounts(articleItemList, () -> callback.onSuccess(latestItemList));
                            }
                        }
                    }
                });
            }
        } else {
            callback.onSuccess(new ArrayList<RecentArticleItem>());
        }
    }

    /**
     * 댓글 수는 Articles에 저장되지 않으므로(LMS가 내려주던 값) Replys/{articleKey}의 자식 수로 센다.
     * 모든 글의 조회가 끝난 뒤 한 번만 onComplete를 부르고, 조회에 실패한 글은 replyCount를 비워 "댓글"로만 보이게 한다.
     */
    private void fetchReplyCounts(List<Map.Entry<String, ArticleItem>> articleItemList, Runnable onComplete) {
        if (articleItemList.isEmpty()) {
            onComplete.run();
            return;
        }
        DatabaseReference replysReference = FirebaseDatabase.getInstance().getReference("Replys");
        AtomicInteger remaining = new AtomicInteger(articleItemList.size());

        for (Map.Entry<String, ArticleItem> entry : articleItemList) {
            replysReference.child(entry.getKey()).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    entry.getValue().setReplyCount(String.valueOf(dataSnapshot.getChildrenCount()));
                    complete();
                }

                @Override
                public void onCancelled(@NonNull DatabaseError databaseError) {
                    Log.e("파이어베이스", databaseError.getMessage());
                    complete();
                }

                private void complete() {
                    if (remaining.decrementAndGet() == 0) {
                        onComplete.run();
                    }
                }
            });
        }
    }

    public void getArticleData(String articleKey, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Articles");

        callback.onLoading();
        databaseReference.child(mGroupKey).child(articleKey).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                ArticleItem value = dataSnapshot.getValue(ArticleItem.class);

                if (value != null) {
                    callback.onSuccess(value);
                } else {
                    callback.onFailure(new Exception("삭제된 게시글입니다."));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    public void addArticle(User user, String title, String content, List<String> imageList, YouTubeItem youTubeItem, PollItem pollItem, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Articles");
        DatabaseReference article = databaseReference.child(mGroupKey).push();

        article.setValue(new HashMap<String, Object>() {
            {
                put("uid", user.getUid());
                put("name", user.getName());
                put("title", title);
                put("timestamp", System.currentTimeMillis());
                put("content", TextUtils.isEmpty(content) ? null : content);
                put("images", imageList);
                put("youtube", youTubeItem);
                put("poll", pollItem);
            }
        });
        callback.onSuccess(article.getKey());
    }

    public void setArticle(String articleKey, String title, String content, List<String> imageList, YouTubeItem youTubeItem, PollItem pollItem, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference("Articles");
        Query query = databaseReference.child(mGroupKey).child(articleKey);

        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                ArticleItem articleItem = dataSnapshot.getValue(ArticleItem.class);

                if (articleItem != null) {
                    // 덮어쓰기 전에 기존 목록을 떠둔다. 수정 화면에서 빠진 이미지는 이 차집합으로만 알 수 있다.
                    final List<String> oldImageList = articleItem.getImages() != null
                            ? new ArrayList<>(articleItem.getImages())
                            : null;
                    PollItem oldPollItem = articleItem.getPoll();
                    boolean isSamePoll = oldPollItem != null && pollItem != null && oldPollItem.getCreatedAt() == pollItem.getCreatedAt();
                    boolean isPollChanged = isSamePoll ? !oldPollItem.hasSameContent(pollItem) : oldPollItem != pollItem;
                    Map<String, Object> childUpdates = new HashMap<>();

                    // 수정하는 동안 누군가 투표했을 수 있다
                    if (isSamePoll && isPollChanged && oldPollItem.totalVoteCount() > 0) {
                        callback.onFailure(new IllegalStateException("이미 투표한 사람이 있어 투표를 수정할 수 없습니다."));
                        return;
                    }
                    articleItem.setTitle(title);
                    articleItem.setContent(TextUtils.isEmpty(content) ? null : content);
                    articleItem.setImages(imageList.isEmpty() ? null : imageList);
                    articleItem.setYoutube(youTubeItem);
                    childUpdates.put("title", articleItem.getTitle());
                    childUpdates.put("content", articleItem.getContent());
                    childUpdates.put("images", articleItem.getImages());
                    childUpdates.put("youtube", articleItem.getYoutube());
                    // 글 전체를 덮어쓰면 그 사이에 들어온 투표가 사라지므로, 투표는 바뀌었을 때만 쓴다
                    if (isPollChanged) {
                        articleItem.setPoll(pollItem);
                        childUpdates.put("poll", pollItem);
                    }
                    query.getRef().updateChildren(childUpdates, (error, reference) -> {
                        // 수정이 실제로 반영된 뒤에 지워야 실패 시 파일만 날아가는 일이 없다.
                        if (error == null) {
                            StorageCleaner.deleteRemoved(oldImageList, imageList);
                        }
                    });
                    callback.onSuccess(articleItem);
                } else {
                    callback.onSuccess(null);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                databaseError.toException().printStackTrace();
                callback.onFailure(databaseError.toException());
            }
        });
    }

    public void removeArticle(String articleKey, Callback callback) {
        DatabaseReference articlesReference = FirebaseDatabase.getInstance().getReference("Articles");
        DatabaseReference replysReference = FirebaseDatabase.getInstance().getReference("Replys");
        DatabaseReference articleReference = articlesReference.child(mGroupKey).child(articleKey);

        callback.onLoading();

        // 글을 지우고 나면 이미지 목록을 알 수 없으므로 먼저 읽어둔다.
        articleReference.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                ArticleItem articleItem = dataSnapshot.getValue(ArticleItem.class);

                removeArticleData(articleReference, replysReference, articleKey, callback);
                if (articleItem != null) {
                    StorageCleaner.delete(articleItem.getImages());
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                // 이미지 목록을 못 읽어도 글 삭제 자체는 진행한다.
                removeArticleData(articleReference, replysReference, articleKey, callback);
            }
        });
    }

    private void removeArticleData(DatabaseReference articleReference, DatabaseReference replysReference, String articleKey, Callback callback) {
        articleReference.removeValue();
        replysReference.child(articleKey).removeValue();
        callback.onSuccess(null);
    }

    /**
     * 글에 첨부된 투표를 실시간으로 받는다. 투표가 없거나 지워지면 null을 넘긴다.
     */
    public void setPollListener(String articleKey, Callback callback) {
        removePollListener();
        mPollReference = FirebaseDatabase.getInstance().getReference("Articles").child(mGroupKey).child(articleKey).child("poll");
        mPollListener = mPollReference.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                callback.onSuccess(dataSnapshot.getValue(PollItem.class));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    public void removePollListener() {
        if (mPollListener != null) {
            mPollReference.removeEventListener(mPollListener);
            mPollListener = null;
        }
    }

    /**
     * 가입이 승인된 그룹원(members 값이 true)만 투표할 수 있다.
     *
     * @param optionIndex 고른 항목의 순번. null이면 투표를 취소한다
     */
    public void vote(String articleKey, String uid, long pollCreatedAt, Integer optionIndex, Callback callback) {
        DatabaseReference databaseReference = FirebaseDatabase.getInstance().getReference();

        databaseReference.child("Groups").child(mGroupKey).child("members").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (Boolean.TRUE.equals(dataSnapshot.getValue(Boolean.class))) {
                    runVoteTransaction(databaseReference.child("Articles").child(mGroupKey).child(articleKey).child("poll"), uid, pollCreatedAt, optionIndex, callback);
                } else {
                    callback.onFailure(new IllegalStateException("그룹원만 투표할 수 있습니다."));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                callback.onFailure(databaseError.toException());
            }
        });
    }

    /**
     * 그 사이 글이나 투표가 지워졌으면 votes만 남은 글이 생기지 않도록 트랜잭션으로 확인하고 쓴다.
     */
    private void runVoteTransaction(DatabaseReference pollReference, String uid, long pollCreatedAt, Integer optionIndex, Callback callback) {
        pollReference.runTransaction(new Transaction.Handler() {
            @NonNull
            @Override
            public Transaction.Result doTransaction(@NonNull MutableData currentData) {
                PollItem pollItem = currentData.getValue(PollItem.class);

                // 서버 값을 받기 전에는 null로 불리므로 그대로 돌려주면 실제 값으로 다시 불린다
                if (pollItem != null) {
                    if (pollItem.getCreatedAt() != pollCreatedAt || (optionIndex != null && optionIndex >= pollItem.optionCount())) {
                        return Transaction.abort();
                    }
                    currentData.child("votes").child(uid).setValue(optionIndex);
                }
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error, boolean committed, DataSnapshot currentData) {
                if (error != null) {
                    callback.onFailure(error.toException());
                } else if (!committed || currentData == null || !currentData.exists()) {
                    callback.onFailure(new IllegalStateException("투표가 수정되었거나 삭제되었습니다."));
                } else {
                    callback.onSuccess(optionIndex);
                }
            }
        });
    }

    /**
     * LMS 서버가 닫혀 이미지 업로드 엔드포인트를 쓸 수 없으므로 Firebase Storage에 올리고 다운로드 URL을 돌려준다.
     * 상위 계층은 URL 문자열만 받으므로 기존 계약(onSuccess(String))은 그대로다.
     *
     * @param cookie 로그인 시 CookieManager에 넣어둔 Firebase uid (LoginViewModel 참고)
     */
    public void addArticleImage(String cookie, Bitmap bitmap, Callback callback) {
        if (bitmap != null) {
            ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            StorageReference storageReference = FirebaseStorage.getInstance()
                    .getReference("article_images")
                    .child(resolveUid(cookie))
                    .child(System.currentTimeMillis() + ".jpg");

            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
            callback.onLoading();
            storageReference.putBytes(byteArrayOutputStream.toByteArray())
                    .continueWithTask(task -> {
                        if (!task.isSuccessful() && task.getException() != null) {
                            throw task.getException();
                        }
                        return storageReference.getDownloadUrl();
                    })
                    .addOnSuccessListener(uri -> callback.onSuccess(uri.toString()))
                    .addOnFailureListener(e -> {
                        Log.e("ArticleRemoteDataSource", "이미지 업로드 실패", e);
                        callback.onFailure(e);
                    });
        } else {
            callback.onFailure(new IllegalArgumentException("이미지가 비어있습니다."));
        }
    }

    /**
     * 저장 경로를 유저별로 나누기 위한 uid. 쿠키에 값이 없으면 현재 로그인 세션에서 채운다.
     */
    private String resolveUid(String cookie) {
        if (!TextUtils.isEmpty(cookie)) {
            return cookie;
        }
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();

        return firebaseUser != null ? firebaseUser.getUid() : "anonymous";
    }




}