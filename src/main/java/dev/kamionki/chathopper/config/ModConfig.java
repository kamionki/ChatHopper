package dev.kamionki.chathopper.config;

import java.util.ArrayList;
import java.util.List;

public final class ModConfig {
    public List<TabConfig> tabs = new ArrayList<>();
    public List<KeywordFinder> finders = new ArrayList<>();
    public List<WindowLayout> windows = new ArrayList<>();

    public static ModConfig createDefault() {
        ModConfig config = new ModConfig();
        config.tabs.add(new TabConfig("main", "All", false, TabFormat.defaultMain()));
        config.tabs.add(new TabConfig("alerts", "Alerts", false, TabFormat.defaultAlerts()));
        config.windows.add(new WindowLayout(
                "main_window", 2, -1, 320, 180, false,
                List.of("main", "alerts"), "main"
        ));
        return config;
    }

    public void sanitize() {
        if (tabs == null) tabs = new ArrayList<>();
        if (finders == null) finders = new ArrayList<>();
        if (windows == null) windows = new ArrayList<>();

        if (tabs.stream().noneMatch(t -> "main".equals(t.id()))) {
            tabs.addFirst(new TabConfig("main", "All", false, TabFormat.defaultMain()));
        }
        if (tabs.stream().noneMatch(t -> "alerts".equals(t.id()))) {
            tabs.add(new TabConfig("alerts", "Alerts", false, TabFormat.defaultAlerts()));
        }
        if (windows.isEmpty()) {
            windows.add(new WindowLayout(
                    "main_window", 2, -1, 320, 180, false,
                    List.of("main", "alerts"), "main"
            ));
        }
    }
}