package com.hhp227.yu_minigroup.dto;

import android.os.Parcel;
import android.os.Parcelable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 게시글에 첨부한 투표 (Articles/{groupKey}/{articleKey}/poll).
 * votes는 투표한 사람의 uid와 고른 항목의 순번이고, createdAt은 같은 투표인지 구분하는 데 쓴다.
 * Firebase가 get/is로 시작하는 메서드를 저장하므로 계산용 메서드 이름은 get/is로 시작하지 않게 한다.
 */
public class PollItem implements Parcelable {
    public static final int MIN_OPTION_COUNT = 2;

    public static final int MAX_OPTION_COUNT = 10;

    private boolean anonymous;

    private long createdAt;

    private String question;

    private List<String> options;

    private Map<String, Integer> votes;

    public PollItem() {
    }

    public PollItem(String question, List<String> options, boolean anonymous, long createdAt) {
        this.question = question;
        this.options = options;
        this.anonymous = anonymous;
        this.createdAt = createdAt;
    }

    protected PollItem(Parcel in) {
        anonymous = in.readByte() != 0;
        createdAt = in.readLong();
        question = in.readString();
        options = in.createStringArrayList();
        int size = in.readInt();

        if (size >= 0) {
            votes = new HashMap<>();

            for (int i = 0; i < size; i++) {
                votes.put(in.readString(), in.readInt());
            }
        }
    }

    public static final Creator<PollItem> CREATOR = new Creator<PollItem>() {
        @Override
        public PollItem createFromParcel(Parcel in) {
            return new PollItem(in);
        }

        @Override
        public PollItem[] newArray(int size) {
            return new PollItem[size];
        }
    };

    public boolean isAnonymous() {
        return anonymous;
    }

    public void setAnonymous(boolean anonymous) {
        this.anonymous = anonymous;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public List<String> getOptions() {
        return options;
    }

    public void setOptions(List<String> options) {
        this.options = options;
    }

    public Map<String, Integer> getVotes() {
        return votes;
    }

    public void setVotes(Map<String, Integer> votes) {
        this.votes = votes;
    }

    public int optionCount() {
        return options != null ? options.size() : 0;
    }

    public int totalVoteCount() {
        int count = 0;

        for (int i = 0; i < optionCount(); i++) {
            count += voters(i).size();
        }
        return count;
    }

    // 항목을 고른 사람들의 uid
    public List<String> voters(int optionIndex) {
        List<String> uidList = new ArrayList<>();

        if (votes != null) {
            for (Map.Entry<String, Integer> entry : votes.entrySet()) {
                if (entry.getValue() != null && entry.getValue() == optionIndex) {
                    uidList.add(entry.getKey());
                }
            }
        }
        return uidList;
    }

    // 투표하지 않았으면 null
    public Integer voteOf(String uid) {
        Integer optionIndex = votes != null && uid != null ? votes.get(uid) : null;

        return optionIndex != null && optionIndex >= 0 && optionIndex < optionCount() ? optionIndex : null;
    }

    public boolean hasSameContent(PollItem other) {
        return anonymous == other.anonymous
                && (question != null ? question.equals(other.question) : other.question == null)
                && (options != null ? options.equals(other.options) : other.options == null);
    }

    // 게시글 목록에 보여주는 요약
    public String summaryText() {
        return (anonymous ? "익명 투표" : "공개 투표") + " · 항목 " + optionCount() + "개 · " + totalVoteCount() + "명 참여";
    }

    // 작성 화면의 미리보기
    public String previewText() {
        StringBuilder builder = new StringBuilder("[투표] ").append(question);

        for (int i = 0; i < optionCount(); i++) {
            builder.append("\n○ ").append(options.get(i));
        }
        return builder.append(anonymous ? "\n익명 투표" : "\n공개 투표").toString();
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel parcel, int i) {
        parcel.writeByte((byte) (anonymous ? 1 : 0));
        parcel.writeLong(createdAt);
        parcel.writeString(question);
        parcel.writeStringList(options);
        parcel.writeInt(votes != null ? votes.size() : -1);
        if (votes != null) {
            for (Map.Entry<String, Integer> entry : votes.entrySet()) {
                parcel.writeString(entry.getKey());
                parcel.writeInt(entry.getValue() != null ? entry.getValue() : -1);
            }
        }
    }
}
