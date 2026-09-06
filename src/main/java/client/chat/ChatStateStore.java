package client.chat;

import protocol.message.ChatMessageBroadcast;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public final class ChatStateStore {
    private static final int DEFAULT_CAPACITY = 200;
    private final int capacity;
    private final ArrayDeque<ChatMessageView> messages = new ArrayDeque<>();
    private final HashSet<String> receivedIds = new HashSet<>();

    public ChatStateStore() {
        this(DEFAULT_CAPACITY);
    }

    public ChatStateStore(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
    }

    public synchronized boolean apply(ChatMessageBroadcast broadcast) {
        ChatMessageView message = ChatMessageView.from(Objects.requireNonNull(broadcast, "broadcast"));
        if (!receivedIds.add(message.id())) return false;
        messages.addLast(message);
        while (messages.size() > capacity) {
            receivedIds.remove(messages.removeFirst().id());
        }
        return true;
    }

    public synchronized List<ChatMessageView> messages() {
        return List.copyOf(messages);
    }

    public synchronized void clear() {
        messages.clear();
        receivedIds.clear();
    }
}
