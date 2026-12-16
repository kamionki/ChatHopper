package dev.kamionki.chathopper.config;

public record TabConfig(
        String id,
        String name,
        boolean removable,
        TabFormat format
) {
    public TabConfig {
        if (name == null || name.isBlank()) {
            name = id;
        }
        if (format == null) {
            format = TabFormat.defaultAlerts();
        }
    }
}