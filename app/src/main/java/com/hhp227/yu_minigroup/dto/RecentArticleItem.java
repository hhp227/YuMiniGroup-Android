package com.hhp227.yu_minigroup.dto;

/*메인화면 "새로운 소식"의 한 줄. 게시글과 그 글이 올라온 그룹을 함께 담는다*/
public class RecentArticleItem {
    private final String groupKey, articleKey;

    private final GroupItem group;

    private final ArticleItem article;

    public RecentArticleItem(String groupKey, GroupItem group, String articleKey, ArticleItem article) {
        this.groupKey = groupKey;
        this.group = group;
        this.articleKey = articleKey;
        this.article = article;
    }

    public String getGroupKey() {
        return groupKey;
    }

    public GroupItem getGroup() {
        return group;
    }

    public String getArticleKey() {
        return articleKey;
    }

    public ArticleItem getArticle() {
        return article;
    }
}
