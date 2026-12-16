package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.TabConfig;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public final class ChatTab {
    private TabConfig config;
    private final Deque<ChatMessage> messages = new ArrayDeque<>(64);
    private int scrollOffset = 0; // 0 = pinned to newest bottom line
    private int unreadCount = 0;
    private long revision = 0;

    public ChatTab(TabConfig config) {
        this.config = config;
    }

    public String id() {
        return config.id();
    }

    public TabConfig config() {
        return config;
    }

    public int maxMessages() {
        return Math.max(1, config.format().maxMessages());
    }

    public void updateConfig(TabConfig newConfig) {
        this.config = newConfig;
        int cap = maxMessages();
        while (messages.size() > cap) {
            messages.removeFirst();
        }
        this.scrollOffset = Math.min(this.scrollOffset, Math.max(0, messages.size() - 1));
        this.revision++;
    }

    public void addMessage(ChatMessage message) {
        int cap = maxMessages();
        while (messages.size() >= cap) {
            messages.removeFirst();
        }
        messages.addLast(message);
        if (scrollOffset > 0) {
            scrollOffset++; // Keep view steady if user scrolled up reading history
        }
        revision++;
    }

    public List<ChatMessage> snapshotMessages() {
        return List.copyOf(messages);
    }

    public int size() {
        return messages.size();
    }

    public long revision() {
        return revision;
    }

    public int scrollOffset() {
        return scrollOffset;
    }

    public void setScrollOffset(int offset) {
        this.scrollOffset = Math.max(0, offset);
    }

    public int unreadCount() {
        return unreadCount;
    }

    public void incrementUnread() {
        this.unreadCount++;
    }

    public void clearUnread() {
        this.unreadCount = 0;
    }
}