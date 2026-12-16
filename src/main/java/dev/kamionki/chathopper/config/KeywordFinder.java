package dev.kamionki.chathopper.config;

import java.util.List;

public record KeywordFinder(
        String id,
        String name,
        boolean enabled,
        List<String> keywords,
        String targetTabId,
        RouteMode routeMode,
        boolean wholeWord,
        boolean caseSensitive,
        boolean regex,
        int highlightColor,
        Integer rowTintColor,
        String soundId,
        float volume,
        float pitch,
        int cooldownMs
) {
    // constructor: runs automatically to guard against nulls or invalid numbers
    public KeywordFinder {
        keywords = (keywords == null) ? List.of() : List.copyOf(keywords);
        soundId = (soundId == null || soundId.isBlank())
                ? "minecraft:entity.experience_orb.pickup"
                : soundId;

        if (targetTabId == null || targetTabId.isBlank()) {
            targetTabId = "alerts";
        }

        if (routeMode == null) {
            routeMode = RouteMode.MOVE;
        }

        cooldownMs = Math.max(0, cooldownMs);
    }

    // Convenience helper so commands & tests don't have to pass all 15 arguments every time
    public static KeywordFinder simple(
            String id,
            String name,
            List<String> keywords,
            String targetTabId,
            RouteMode routeMode
    ) {
        return new KeywordFinder(
                id,
                name,
                true,
                keywords,
                targetTabId,
                routeMode,
                false,
                false,
                false,
                0xFFD700, // Gold hex color
                null,     // No row background tint by default
                "minecraft:entity.experience_orb.pickup",
                1.0f,
                1.0f,
                1000      // 1-second spam cooldown
        );
    }
}