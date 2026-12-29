package com.hhp227.yu_minigroup.dto;

import com.google.firebase.database.Exclude;

import java.util.Map;

public class GroupItem {
    private boolean isAdmin;
    private int memberCount;
    private long timestamp;
    private String id, author, authorUid, image, name, info, description, joinType;
    private Map<String, Boolean> members;

    private Map<String, Long> joinTimes;

    public GroupItem() {
    }

    public GroupItem(String id, boolean isAdmin, long timestamp, String author, String authorUid, String image, String name, String info, String description, String joinType) {
        this.id = id;
        this.isAdmin = isAdmin;
        this.timestamp = timestamp;
        this.author = author;
        this.authorUid = authorUid;
        this.image = image;
        this.name = name;
        this.info = info;
        this.description = description;
        this.joinType = joinType;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    // 사용자마다 다른 값이라 Firebase에 저장하지 않는다 (읽을 때 GroupRemoteDataSource가 authorUid로 채운다)
    @Exclude
    public boolean isAdmin() {
        return isAdmin;
    }

    @Exclude
    public void setAdmin(boolean admin) {
        isAdmin = admin;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getAuthorUid() {
        return authorUid;
    }

    public void setAuthorUid(String authorUid) {
        this.authorUid = authorUid;
    }

    public String getImage() {
        return image;
    }

    public void setImage(String image) {
        this.image = image;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getInfo() {
        return info;
    }

    public void setInfo(String info) {
        this.info = info;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getJoinType() {
        return joinType;
    }

    public void setJoinType(String joinType) {
        this.joinType = joinType;
    }

    public Map<String, Boolean> getMembers() {
        return members;
    }

    public void setMembers(Map<String, Boolean> members) {
        this.members = members;
    }

    // 멤버별 가입(승인 대기 중이면 신청) 시각
    public Map<String, Long> getJoinTimes() {
        return joinTimes;
    }

    public void setJoinTimes(Map<String, Long> joinTimes) {
        this.joinTimes = joinTimes;
    }

    // 화면에 보여줄 멤버수. memberCount에는 승인 대기(false)도 들어 있어 가입한 멤버(true)만 센다
    @Exclude
    public int getApprovedMemberCount() {
        if (members != null) {
            int count = 0;

            for (Boolean isApproved : members.values()) {
                if (Boolean.TRUE.equals(isApproved)) {
                    count++;
                }
            }
            return count;
        } else {
            return memberCount;
        }
    }

    public int getMemberCount() {
        return memberCount;
    }

    public void setMemberCount(int memberCount) {
        this.memberCount = memberCount;
    }
}
