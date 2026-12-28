package com.hhp227.yu_minigroup.dto;

/*채팅 목록의 한 줄. 그룹 채팅방이면 receiver가 그룹 key, 1:1 채팅방이면 상대방 uid이다*/
public class ChatRoomItem {
    private final String receiver, name, image, message;

    private final boolean groupChat;

    private final long timestamp;

    // 내가 아직 읽지 않은 메시지 수
    private final int unreadCount;

    public ChatRoomItem(String receiver, boolean groupChat, String name, String image, String message, long timestamp, int unreadCount) {
        this.receiver = receiver;
        this.groupChat = groupChat;
        this.name = name;
        this.image = image;
        this.message = message;
        this.timestamp = timestamp;
        this.unreadCount = unreadCount;
    }

    public String getReceiver() {
        return receiver;
    }

    public boolean isGroupChat() {
        return groupChat;
    }

    public String getName() {
        return name;
    }

    public String getImage() {
        return image;
    }

    public String getMessage() {
        return message;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public int getUnreadCount() {
        return unreadCount;
    }
}
