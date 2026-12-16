package dev.kamionki.chathopper.config;

public record TabFormat(
        float textScale,
        float bgOpacity,
        int lineSpacing,
        int fadeSeconds,
        boolean showTimestamps,
        int accentColor,
        int maxMessages
) {
    public static final int DEFAULT_MAX_MESSAGES = 200;
    public static final int MIN_MAX_MESSAGES = 50;
    public static final int MAX_MAX_MESSAGES = 5000;

    public TabFormat {
        textScale = Math.clamp(textScale, 0.5f, 1.5f);
        bgOpacity = Math.clamp(bgOpacity, 0.0f, 1.0f);
        lineSpacing = Math.clamp(lineSpacing, 0, 6);
        fadeSeconds = Math.max(0, fadeSeconds);
        maxMessages = (maxMessages <= 0)
                ? DEFAULT_MAX_MESSAGES
                : Math.clamp(maxMessages, MIN_MAX_MESSAGES, MAX_MAX_MESSAGES);
    }

    public TabFormat(
            float textScale,
            float bgOpacity,
            int lineSpacing,
            int fadeSeconds,
            boolean showTimestamps,
            int accentColor
    ) {
        this(textScale, bgOpacity, lineSpacing, fadeSeconds, showTimestamps, accentColor, DEFAULT_MAX_MESSAGES);
    }

    public static TabFormat defaultMain() {
        return new TabFormat(1.0f, 0.5f, 1, 10, false, 0xFFFFFF, DEFAULT_MAX_MESSAGES);
    }

    public static TabFormat defaultAlerts() {
        return new TabFormat(1.0f, 0.55f, 1, 0, true, 0xFFD700, DEFAULT_MAX_MESSAGES);
    }
}