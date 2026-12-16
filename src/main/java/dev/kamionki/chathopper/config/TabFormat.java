package dev.kamionki.chathopper.config;

public record TabFormat(
        float textScale,
        float bgOpacity,
        int lineSpacing,
        int fadeSeconds,
        boolean showTimestamps,
        int accentColor
) {
    public TabFormat {

        textScale = Math.clamp(textScale, 0.5f, 1.5f);
        bgOpacity = Math.clamp(bgOpacity, 0.0f, 1.0f);
        lineSpacing = Math.clamp(lineSpacing, 0, 6);

        fadeSeconds = Math.max(0, fadeSeconds);
    }

    public static TabFormat defaultMain() {
        return new TabFormat(1.0f, 0.5f, 1, 10, false, 0xFFFFFF);
    }

    public static TabFormat defaultAlerts() {
        return new TabFormat(1.0f, 0.55f, 1, 0, true, 0xFFD700);
    }
}