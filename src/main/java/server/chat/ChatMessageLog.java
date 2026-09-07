package server.chat;

import protocol.message.ChatMessageBroadcast;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatMessageLog {
    private static final int DEFAULT_CHANNEL_CAPACITY = 200;
    private final int channelCapacity;
    private final ConcurrentHashMap<String, ArrayDeque<ChatMessageBroadcast>> channels = new ConcurrentHashMap<>();

    public ChatMessageLog() {
        this(DEFAULT_CHANNEL_CAPACITY);
    }

    public ChatMessageLog(int channelCapacity) {
        if (channelCapacity < 1) throw new IllegalArgumentException("channelCapacity must be positive");
        this.channelCapacity = channelCapacity;
    }

    public void append(ChatMessageBroadcast message) {
        ChatMessageBroadcast entry = Objects.requireNonNull(message, "message");
        ArrayDeque<ChatMessageBroadcast> channel = channels.computeIfAbsent(
                entry.channelId(), ignored -> new ArrayDeque<>());
        synchronized (channel) {
            channel.addLast(entry);
            while (channel.size() > channelCapacity) channel.removeFirst();
        }
    }

    public List<ChatMessageBroadcast> history(String channelId) {
        ArrayDeque<ChatMessageBroadcast> channel = channels.get(
                Objects.requireNonNull(channelId, "channelId"));
        if (channel == null) return List.of();
        synchronized (channel) {
            return List.copyOf(channel);
        }
    }
}
