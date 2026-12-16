package dev.kamionki.chathopper.core;

import dev.kamionki.chathopper.config.KeywordFinder;
import dev.kamionki.chathopper.config.RouteMode;
import dev.kamionki.chathopper.config.TabConfig;
import dev.kamionki.chathopper.config.TabFormat;
import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

public final class ChatRouter {
    private final Map<String, ChatTab> tabs = new LinkedHashMap<>();

    public void syncTabs(List<TabConfig> tabConfigs) {
        Set<String> validIds = new LinkedHashSet<>();
        for (TabConfig cfg : tabConfigs) {
            validIds.add(cfg.id());
            ChatTab existing = tabs.get(cfg.id());
            if (existing != null) {
                existing.updateConfig(cfg);
            } else {
                tabs.put(cfg.id(), new ChatTab(cfg));
            }
        }
        validIds.add("main");
        validIds.add("alerts");
        tabs.keySet().retainAll(validIds);

        tabs.computeIfAbsent("main", id -> new ChatTab(new TabConfig("main", "All", false, TabFormat.defaultMain())));
        tabs.computeIfAbsent("alerts", id -> new ChatTab(new TabConfig("alerts", "Alerts", false, TabFormat.defaultAlerts())));
    }

    public ChatTab getTab(String id) {
        return tabs.get(id);
    }

    public Collection<ChatTab> getAllTabs() {
        return tabs.values();
    }

    public void route(
            Component original,
            Component highlighted,
            List<KeywordFinder> matchedFinders,
            Predicate<String> isTabCurrentlyVisible
    ) {
        ChatTab mainTab = tabs.get("main");

        // 0 matches -> goes straight to Main
        if (matchedFinders == null || matchedFinders.isEmpty()) {
            mainTab.addMessage(ChatMessage.of(original, null));
            return;
        }

        // Pick rowTintColor from the first matching finder that defines one
        Integer rowTint = matchedFinders.stream()
                .map(KeywordFinder::rowTintColor)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);

        ChatMessage alertMsg = ChatMessage.of(highlighted, rowTint);

        // Route once to each unique target tab (falling back to "alerts" if deleted)
        Set<String> deliveredTabs = new LinkedHashSet<>();
        for (KeywordFinder finder : matchedFinders) {
            ChatTab target = tabs.get(finder.targetTabId());
            if (target == null) {
                target = tabs.get("alerts");
            }
            if (deliveredTabs.add(target.id())) {
                target.addMessage(alertMsg);
                if (!isTabCurrentlyVisible.test(target.id())) {
                    target.incrementUnread();
                }
            }
        }

        boolean keepInMain = matchedFinders.stream()
                .allMatch(f -> f.routeMode() == RouteMode.COPY);

        if (keepInMain && !deliveredTabs.contains("main")) {
            mainTab.addMessage(alertMsg);
        }
    }
}