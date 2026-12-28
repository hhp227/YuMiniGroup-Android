package com.hhp227.yu_minigroup.dto;

import java.util.Map;

/**
 * 채팅방 참여자가 어디까지 읽었는지 나타낸다. 메시지 key(pushId)는 보낸 순서대로 커지므로, 마지막으로 읽은 key보다 큰 메시지는 안 읽은 것이다.
 */
public class ReadStatus {
    // 읽음 기록을 남기기 시작한 시각(2026-12-28 00:00 KST). 그 전 메시지는 읽었는지 알 수 없어 표시하지 않는다
    private static final long START_TIMESTAMP = 1798383600000L;

    // 참여자 uid와 참여한 시각
    private final Map<String, Long> joinTimes;

    // 참여자 uid와 마지막으로 읽은 메시지 key
    private final Map<String, String> lastReadKeys;

    public ReadStatus(Map<String, Long> joinTimes, Map<String, String> lastReadKeys) {
        this.joinTimes = joinTimes;
        this.lastReadKeys = lastReadKeys;
    }

    // 보낸 사람과 지금 보고 있는 나를 빼고, 메시지를 보낸 뒤에 참여한 사람도 뺀다
    public int getUnreadCount(MessageItem messageItem, String currentUserUid) {
        int count = 0;

        if (messageItem.getKey() != null) {
            for (Map.Entry<String, Long> entry : joinTimes.entrySet()) {
                String uid = entry.getKey();

                if (!uid.equals(currentUserUid) && isUnread(messageItem, uid, entry.getValue(), lastReadKeys.get(uid))) {
                    count++;
                }
            }
        }
        return count;
    }

    // uid인 사람이 이 메시지를 아직 읽지 않았으면 true. lastReadKey는 한 번도 읽은 적이 없으면 null이다
    public static boolean isUnread(MessageItem messageItem, String uid, long joinTime, String lastReadKey) {
        return messageItem.getTimestamp() >= START_TIMESTAMP && messageItem.getTimestamp() >= joinTime && !uid.equals(messageItem.getFrom())
                && (lastReadKey == null || lastReadKey.compareTo(messageItem.getKey()) < 0);
    }
}
