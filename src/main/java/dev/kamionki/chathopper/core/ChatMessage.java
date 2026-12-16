package dev.kamionki.chathopper.core;

import net.minecraft.network.chat.Component;
import java.time.Instant;

public record ChatMessage(
        Component content,
        Instant receivedAt,
        long createdMs,
        Integer rowTintColor
) {
    public static ChatMessage of(Component content, Integer rowTintColor) {
        return new ChatMessage(content, Instant.now(), System.currentTimeMillis(), rowTintColor);
    }
}