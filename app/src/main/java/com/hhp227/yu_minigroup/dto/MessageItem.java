package com.hhp227.yu_minigroup.dto;

import com.google.firebase.database.Exclude;
import com.google.firebase.database.PropertyName;

import java.io.Serializable;

public class MessageItem implements Serializable {
    // 채팅 목록, 알림, 이미지와 파일을 모르는 이전 버전 앱에서도 어떤 메시지인지 알 수 있게 본문 앞에 붙인다
    private static final String IMAGE_PREFIX = "[이미지]";

    private static final String FILE_PREFIX = "[파일]";

    private String from;

    private String name;

    private String message;

    private String type;

    private boolean seen;

    private long timestamp;

    // 이미지 메시지일 때만 있는 Storage 다운로드 URL
    private String image;

    // 파일 메시지일 때만 있는 Storage 다운로드 URL과 원래 이름, 크기
    private String fileUrl;

    private String fileName;

    private long fileSize;

    private String key;

    // 내가 보낸 이미지는 업로드 전부터 기기의 사진으로 보여준다
    private String localImage;

    private boolean sending;

    private boolean failed;

    // 이 메시지를 아직 읽지 않은 사람 수
    private int unreadCount;

    public MessageItem() {
    }

    public MessageItem(String from, String name, String message, String type, boolean seen, long timestamp) {
        this.from = from;
        this.name = name;
        this.message = message;
        this.type = type;
        this.seen = seen;
        this.timestamp = timestamp;
    }

    @PropertyName("from")
    public String getFrom() {
        return from;
    }

    @PropertyName("from")
    public void setFrom(String from) {
        this.from = from;
    }

    @PropertyName("name")
    public String getName() {
        return name;
    }

    @PropertyName("name")
    public void setName(String name) {
        this.name = name;
    }

    @PropertyName("message")
    public String getMessage() {
        return message;
    }

    @PropertyName("message")
    public void setMessage(String message) {
        this.message = message;
    }

    @PropertyName("type")
    public String getType() {
        return type;
    }

    @PropertyName("type")
    public void setType(String type) {
        this.type = type;
    }

    @PropertyName("seen")
    public boolean isSeen() {
        return seen;
    }

    @PropertyName("seen")
    public void setSeen(boolean seen) {
        this.seen = seen;
    }

    @PropertyName("timestamp")
    public long getTimestamp() {
        return timestamp;
    }

    @PropertyName("timestamp")
    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    @Exclude
    public String getKey() {
        return key;
    }

    @Exclude
    public void setKey(String key) {
        this.key = key;
    }

    @Exclude
    public int getUnreadCount() {
        return unreadCount;
    }

    @Exclude
    public void setUnreadCount(int unreadCount) {
        this.unreadCount = unreadCount;
    }

    @PropertyName("image")
    public String getImage() {
        return image;
    }

    @PropertyName("image")
    public void setImage(String image) {
        this.image = image;
    }

    @PropertyName("fileUrl")
    public String getFileUrl() {
        return fileUrl;
    }

    @PropertyName("fileUrl")
    public void setFileUrl(String fileUrl) {
        this.fileUrl = fileUrl;
    }

    @PropertyName("fileName")
    public String getFileName() {
        return fileName;
    }

    @PropertyName("fileName")
    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    @PropertyName("fileSize")
    public long getFileSize() {
        return fileSize;
    }

    @PropertyName("fileSize")
    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }

    @Exclude
    public boolean isFile() {
        return fileName != null;
    }

    @Exclude
    public void setLocalImage(String localImage) {
        this.localImage = localImage;
    }

    /*화면에 보여줄 이미지, 텍스트 메시지면 null*/
    @Exclude
    public String getDisplayImage() {
        return localImage != null ? localImage : image;
    }

    /*말풍선에 보여줄 글, 이미지 메시지면 앞에 붙인 표시를 뺀다*/
    @Exclude
    public String getDisplayMessage() {
        String text = message != null ? message : "";

        return getDisplayImage() != null && text.startsWith(IMAGE_PREFIX) ? text.substring(IMAGE_PREFIX.length()).trim() : text;
    }

    /*글 없이 이미지만 보냈거나 파일이면 말풍선을 숨긴다*/
    @Exclude
    public boolean isBubbleVisible() {
        return !isFile() && (getDisplayImage() == null || !getDisplayMessage().isEmpty());
    }

    @Exclude
    public boolean isSending() {
        return sending;
    }

    @Exclude
    public void setSending(boolean sending) {
        this.sending = sending;
    }

    @Exclude
    public boolean isFailed() {
        return failed;
    }

    @Exclude
    public void setFailed(boolean failed) {
        this.failed = failed;
    }

    public static String toImageMessage(String text) {
        return (IMAGE_PREFIX + " " + text).trim();
    }

    public static String toFileMessage(String fileName) {
        return FILE_PREFIX + " " + fileName;
    }
}
